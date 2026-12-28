package com.digiledger.backend.service.impl;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.mapper.*;
import com.digiledger.backend.model.dto.export.DataExportDTO;
import com.digiledger.backend.model.dto.membership.MembershipResponses.ExchangeRateDTO;
import com.digiledger.backend.model.dto.membership.MembershipResponses.SummaryDTO;
import com.digiledger.backend.model.entity.DictMembershipCategory;
import com.digiledger.backend.model.entity.DigitalMembership;
import com.digiledger.backend.model.entity.MembershipRecord;
import com.digiledger.backend.model.enums.MembershipExpireLevel;
import com.digiledger.backend.util.DictIconHelper;
import com.digiledger.backend.util.MembershipCryptoHelper;
import com.digiledger.backend.util.SafeUrlValidator;
import com.digiledger.backend.util.StoragePathHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MembershipDomainAndServiceTest {

    @Mock DigitalMembershipMapper membershipMapper;
    @Mock MembershipRecordMapper recordMapper;
    @Mock DictMembershipCategoryMapper categoryMapper;
    @Mock DictPlatformMapper platformMapper;
    @Mock MembershipImportSourceMapper importSourceMapper;
    @Mock FileAttachmentMapper attachmentMapper;
    @Mock MembershipSettingsService settingsService;
    @Mock StoragePathHelper storagePathHelper;

    @Test
    void testPeriodEndMonthEndAndLeapYear() {
        // 12-26 后接 12-27，按月得到 2027-01-26（无缝衔接无重叠）
        assertEquals(LocalDate.of(2027, 1, 26),
                MembershipDomainSupport.computePeriodEnd(LocalDate.of(2026, 12, 27), "MONTHLY", null));
        // 非闰年 2026-01-31 -> 排他端 02-28 -> 可见 02-27
        assertEquals(LocalDate.of(2026, 2, 27),
                MembershipDomainSupport.computePeriodEnd(LocalDate.of(2026, 1, 31), "MONTHLY", null));
        // 闰年 2024-01-31 -> 排他端 02-29 -> 可见 02-28
        assertEquals(LocalDate.of(2024, 2, 28),
                MembershipDomainSupport.computePeriodEnd(LocalDate.of(2024, 1, 31), "MONTHLY", null));
    }

    @Test
    void testMoneyNormalizationPreventsDefaultFxOne() {
        // 外币双空：严格保持 NULL，绝不默认填 1
        var unknown = MembershipDomainSupport.normalizeMoney("USD", new BigDecimal("2.99"), null, null);
        assertEquals("USD", unknown.currency());
        assertNull(unknown.exchangeRate());
        assertNull(unknown.amountCny());

        // 仅传实付 CNY：不反推汇率
        var manualCny = MembershipDomainSupport.normalizeMoney("USD", new BigDecimal("20"), null, new BigDecimal("145"));
        assertNull(manualCny.exchangeRate());
        assertEquals(new BigDecimal("145.00"), manualCny.amountCny());

        // 双传偏差 > 0.01 拒绝
        assertThrows(BizException.class, () ->
                MembershipDomainSupport.normalizeMoney("USD", new BigDecimal("20"), new BigDecimal("7.25"), new BigDecimal("146")));

        // 双传偏差 <= 0.01 通过，以 amountCny 为权威值
        var dual = MembershipDomainSupport.normalizeMoney("USD", new BigDecimal("20"), new BigDecimal("7.25"), new BigDecimal("145.01"));
        assertEquals(new BigDecimal("145.01"), dual.amountCny());
    }

    @Test
    void testStatusTruthTableAndManualOverrideProtection() {
        LocalDate today = LocalDate.of(2026, 12, 21);

        // 手动终态 STOPPED 永远优先于过期
        DigitalMembership stopped = new DigitalMembership();
        stopped.setBillingType("RECURRING");
        stopped.setManualStatus("STOPPED");
        stopped.setLegacyExpireDate(today.minusDays(10));
        assertEquals("STOPPED", MembershipDomainSupport.deriveStatus(stopped, List.of(), today));
        assertEquals(MembershipExpireLevel.MUTED, MembershipDomainSupport.expireLevel(stopped, today.minusDays(10), today));

        // 永久买断固定 NORMAL（不是 MUTED）
        DigitalMembership perm = new DigitalMembership();
        perm.setBillingType("PERMANENT");
        assertEquals(MembershipExpireLevel.NORMAL, MembershipDomainSupport.expireLevel(perm, null, today));

        // 充值全部用完 -> EXHAUSTED；撤销一笔 -> ACTIVE；单次购买不进入 EXHAUSTED
        DigitalMembership rc = new DigitalMembership();
        rc.setBillingType("RECHARGE");
        MembershipRecord r1 = new MembershipRecord();
        r1.setRecordType("TOPUP");
        r1.setExhaustedDate(LocalDate.of(2026, 10, 23));
        assertEquals("EXHAUSTED", MembershipDomainSupport.deriveStatus(rc, List.of(r1), today));
        r1.setExhaustedDate(null);
        assertEquals("ACTIVE", MembershipDomainSupport.deriveStatus(rc, List.of(r1), today));

        DigitalMembership ot = new DigitalMembership();
        ot.setBillingType("ONE_TIME");
        r1.setExhaustedDate(LocalDate.of(2026, 10, 23));
        assertEquals("ACTIVE", MembershipDomainSupport.deriveStatus(ot, List.of(r1), today));
    }

    @Test
    void testCryptoHelperAesGcmAndKeyRotationAndNoPlaintextFallback() {
        // 无密钥严禁明文回退
        MembershipCryptoHelper unconfigured = new MembershipCryptoHelper("", Map.of());
        BizException ex = assertThrows(BizException.class, () -> unconfigured.encrypt("ABCD-1234-EFGH-5678"));
        assertEquals(ErrorCode.MEMBERSHIP_LICENSE_KEY_UNAVAILABLE, ex.getErrorCode());

        // k1 加密 -> 轮换到 k2 后仍可读取 k1 密文
        byte[] k1 = "01234567890123456789012345678901".getBytes(StandardCharsets.UTF_8);
        byte[] k2 = "abcdefghijklmnopqrstuvwxyz012345".getBytes(StandardCharsets.UTF_8);
        MembershipCryptoHelper v1 = new MembershipCryptoHelper("k1", Map.of("k1", k1));
        String enc = v1.encrypt("56D0-763A-FE86");
        assertTrue(enc.startsWith("enc:v1:k1:"));
        assertEquals("FE86", MembershipCryptoHelper.extractLast4("56D0-763A-FE86"));
        assertNull(MembershipCryptoHelper.extractLast4("SHORT"));
        assertEquals("****FE86", MembershipCryptoHelper.formatMask(true, "FE86"));
        assertEquals("********", MembershipCryptoHelper.formatMask(true, null));

        MembershipCryptoHelper v2 = new MembershipCryptoHelper("k2", Map.of("k1", k1, "k2", k2));
        assertEquals("56D0-763A-FE86", v2.decrypt(enc));
    }

    @Test
    void testCsvFormulaInjectionAndUrlValidation() {
        assertEquals("\"'=SUM(A1:A2)\"", MembershipDomainSupport.csvSafeText("=SUM(A1:A2)"));
        assertEquals("\"'+1+1\"", MembershipDomainSupport.csvSafeText("+1+1"));
        assertEquals("\"'@cmd\"", MembershipDomainSupport.csvSafeText("@cmd"));
        assertEquals("\"\"\"normal\"\"\"", MembershipDomainSupport.csvSafeText("\"normal\""));

        assertThrows(BizException.class, () -> SafeUrlValidator.normalizeHttpUrlOrNull("javascript:alert(1)", "网址"));
        assertThrows(BizException.class, () -> SafeUrlValidator.normalizeHttpUrlOrNull("//evil.com/a", "网址"));
        assertThrows(BizException.class, () -> SafeUrlValidator.normalizeHttpUrlOrNull("https://user:pass@evil.com", "网址"));
        assertEquals("https://chatgpt.com", SafeUrlValidator.normalizeHttpUrlOrNull("https://chatgpt.com", "网址"));

        // DictIconHelper 支持 membership 分组预设
        DictIconHelper iconHelper = new DictIconHelper(storagePathHelper);
        assertEquals("preset:membership/chatgpt", iconHelper.normalizeForStorage("preset:membership/chatgpt", "membership"));
        assertThrows(BizException.class, () -> iconHelper.normalizeForStorage("preset:brand/apple", "membership"));
    }

    @Test
    void testShared6RecordDatasetSummaryAndListPrivacy() throws Exception {
        DictIconHelper iconHelper = new DictIconHelper(storagePathHelper);
        MembershipCryptoHelper crypto = new MembershipCryptoHelper("", Map.of());
        MembershipService service = new MembershipService(
                membershipMapper, recordMapper, categoryMapper, platformMapper,
                importSourceMapper, attachmentMapper, settingsService,
                iconHelper, storagePathHelper, crypto, false);

        DictMembershipCategory cAi = cat(1L, "ai", "AI 类", "#B7FF3C");
        DictMembershipCategory cEff = cat(2L, "efficiency", "效率工具", "#F59E0B");
        DictMembershipCategory cNote = cat(3L, "note", "笔记文档", "#3B82F6");
        DictMembershipCategory cShop = cat(6L, "shopping", "购物生活", "#F97316");
        when(categoryMapper.findAll()).thenReturn(List.of(cAi, cEff, cNote, cShop));
        when(settingsService.getDefaultRemindDays()).thenReturn(30);

        LocalDate today = MembershipDomainSupport.todayShanghai();
        DigitalMembership m1 = mem(101L, "GPT Plus", 1L, "RECURRING", "MONTHLY", "AUTO_RENEW", null, true);
        DigitalMembership m2 = mem(102L, "DeepSeek API", 1L, "RECHARGE", "NONE", "NONE", null, false);
        DigitalMembership m3 = mem(103L, "Quicker", 2L, "PERMANENT", "NONE", "NONE", null, false);
        m3.setLicenseKeyEnc("enc:v1:k1:dummy");
        m3.setLicenseKeyLast4("FE86");
        DigitalMembership m4 = mem(104L, "得到大脑(GET笔记)", 3L, "RECURRING", "YEARLY", "PLANNED", null, true);
        m4.setLegacyExpireDate(today.plusDays(329));
        DigitalMembership m5 = mem(105L, "Tasker", 2L, "PERMANENT", "NONE", "NONE", null, false);
        DigitalMembership m6 = mem(106L, "京东Plus", 6L, "RECURRING", "YEARLY", "PLANNED", null, false);
        m6.setLegacyExpireDate(today.minusDays(10));

        List<MembershipRecord> recs = List.of(
                rec(201L, 101L, "INITIAL", today.minusDays(24), today.minusDays(24), today.plusDays(5), "MONTHLY", null, "20.00", "USD", "7.25", "145.00"),
                rec(202L, 102L, "TOPUP", LocalDate.of(2026, 9, 1), null, null, null, LocalDate.of(2026, 10, 23), "50.00", "CNY", "1.000000", "50.00"),
                rec(203L, 102L, "TOPUP", LocalDate.of(2026, 10, 24), null, null, null, null, "50.00", "CNY", "1.000000", "50.00"),
                rec(204L, 103L, "INITIAL", LocalDate.of(2025, 8, 13), null, null, null, null, "980.00", "CNY", "1.000000", "980.00"),
                rec(207L, 103L, "GIFT", LocalDate.of(2026, 1, 1), null, null, null, null, "0.00", "CNY", "1.000000", "0.00"),
                rec(205L, 104L, "INITIAL", null, null, today.plusDays(329), "YEARLY", null, "159.00", "CNY", "1.000000", "159.00"),
                rec(206L, 105L, "INITIAL", LocalDate.of(2018, 9, 3), null, null, null, null, "2.99", "USD", null, null)
        );
        when(membershipMapper.findAllActive()).thenReturn(List.of(m1, m2, m3, m4, m5, m6));
        when(recordMapper.findByMembershipIds(anyList())).thenReturn(recs);

        SummaryDTO sum = service.summary(null, null, null, null, "year");
        assertEquals(new BigDecimal("1384.00"), sum.totalSpendCny());
        assertEquals(new BigDecimal("159.00"), sum.undatedSpendCny());
        assertEquals(1, sum.undatedRecordCount());
        assertEquals(1, sum.pendingFxRecordCount());
        assertEquals(1, sum.noRecordMembershipCount());
        assertEquals(new BigDecimal("158.25"), sum.estimatedMonthlyRecurringCny());
        assertEquals(new BigDecimal("1899.00"), sum.estimatedYearlyRecurringCny());

        // 列表 JSON 严格不包含 accountHint / hasLicenseKey / licenseKey
        var page = service.list(null, null, null, null, null, null, null, null, null, false, false, null, null, 1, 20);
        String listJson = new ObjectMapper().findAndRegisterModules().writeValueAsString(page);
        assertFalse(listJson.contains("accountHint"));
        assertFalse(listJson.contains("hasLicenseKey"));
        assertFalse(listJson.contains("licenseKey"));

        // 导入端点默认关闭（业务 403）
        BizException impEx = assertThrows(BizException.class, () -> service.importBatch(
                new com.digiledger.backend.model.dto.membership.MembershipRequests.ImportRequest("FEISHU_BASE", "s", true, List.of())));
        assertEquals(ErrorCode.MEMBERSHIP_IMPORT_DISABLED, impEx.getErrorCode());

        // 导出 CSV 含 UTF-8 BOM 且排除敏感字段
        DataExportDTO exp = service.export("csv", "memberships", null, null, null);
        assertTrue(String.valueOf(exp.content()).startsWith("\uFEFF"));
        assertFalse(String.valueOf(exp.content()).contains("licenseKey"));
    }

    @Test
    void testAutoRenewPeriodCalculation() {
        assertEquals(LocalDate.of(2026, 2, 27),
                MembershipDomainSupport.computeAutoRenewPeriodEnd(LocalDate.of(2026, 1, 31), "MONTHLY", null));
        assertEquals(LocalDate.of(2027, 3, 21),
                MembershipDomainSupport.computeAutoRenewPeriodEnd(LocalDate.of(2026, 12, 22), "QUARTERLY", null));
        assertEquals(LocalDate.of(2027, 12, 21),
                MembershipDomainSupport.computeAutoRenewPeriodEnd(LocalDate.of(2026, 12, 22), "YEARLY", null));
        assertEquals(LocalDate.of(2026, 12, 31),
                MembershipDomainSupport.computeAutoRenewPeriodEnd(LocalDate.of(2026, 12, 22), "CUSTOM", 10));
    }

    @Test
    void testAutoRenewUsdLiveAndFallbackAndIdempotent() {
        MembershipService service = spy(new MembershipService(
                membershipMapper, recordMapper, categoryMapper, platformMapper,
                importSourceMapper, attachmentMapper, settingsService,
                new DictIconHelper(storagePathHelper), storagePathHelper,
                new MembershipCryptoHelper("", Map.of()), false
        ));

        // 1. 实时汇率成功：按 2 位小数计算并写入来源说明
        DigitalMembership gpt = mem(1L, "GPT Plus", 1L, "RECURRING", "MONTHLY", "AUTO_RENEW", null, true);
        MembershipRecord prev = rec(10L, 1L, "INITIAL", LocalDate.of(2026, 11, 21),
                LocalDate.of(2026, 11, 21), LocalDate.of(2026, 12, 20), "MONTHLY", null,
                "20.00", "USD", "7.100000", "142.00");
        prev.setPlanName("Plus 月付");
        List<MembershipRecord> store = new ArrayList<>(List.of(prev));
        when(membershipMapper.findByIdForUpdate(1L)).thenReturn(gpt);
        when(recordMapper.findByMembershipId(1L)).thenAnswer(inv -> new ArrayList<>(store));
        when(recordMapper.findBySourceRecordKey("auto-renew:1:2026-12-21")).thenReturn(null);
        doAnswer(inv -> {
            MembershipRecord inserted = inv.getArgument(0);
            inserted.setId(99L);
            store.add(inserted);
            return 1;
        }).when(recordMapper).insert(any(MembershipRecord.class));
        doReturn(new ExchangeRateDTO("USD", new BigDecimal("6.75"), "open.er-api.com", "now"))
                .when(service).fetchExchangeRate("USD");

        int createdLive = service.autoRenewMembership(1L, LocalDate.of(2026, 12, 22));
        assertEquals(1, createdLive);
        MembershipRecord liveRec = store.get(1);
        assertEquals("RENEWAL", liveRec.getRecordType());
        assertEquals(LocalDate.of(2026, 12, 21), liveRec.getPeriodStart());
        assertEquals(LocalDate.of(2027, 1, 20), liveRec.getPeriodEnd());
        assertEquals(new BigDecimal("135.00"), liveRec.getAmountCny());
        assertTrue(liveRec.getNotes().contains("实时汇率"));

        // 2. 实时汇率失败：回退沿用上期汇率
        DigitalMembership claude = mem(2L, "Claude Pro", 1L, "RECURRING", "MONTHLY", "AUTO_RENEW", null, true);
        MembershipRecord cPrev = rec(20L, 2L, "INITIAL", LocalDate.of(2026, 11, 22),
                LocalDate.of(2026, 11, 22), LocalDate.of(2026, 12, 21), "MONTHLY", null,
                "20.00", "EUR", "7.800000", "156.00");
        List<MembershipRecord> cStore = new ArrayList<>(List.of(cPrev));
        when(membershipMapper.findByIdForUpdate(2L)).thenReturn(claude);
        when(recordMapper.findByMembershipId(2L)).thenAnswer(inv -> new ArrayList<>(cStore));
        when(recordMapper.findBySourceRecordKey("auto-renew:2:2026-12-22")).thenReturn(null);
        doThrow(new BizException(ErrorCode.VALIDATION_ERROR, "offline"))
                .when(service).fetchExchangeRate("EUR");
        doAnswer(inv -> {
            MembershipRecord inserted = inv.getArgument(0);
            inserted.setId(100L);
            cStore.add(inserted);
            return 1;
        }).when(recordMapper).insert(any(MembershipRecord.class));

        int createdFallback = service.autoRenewMembership(2L, LocalDate.of(2026, 12, 22));
        assertEquals(1, createdFallback);
        assertEquals(new BigDecimal("156.00"), cStore.get(1).getAmountCny());
        assertTrue(cStore.get(1).getNotes().contains("沿用上期汇率"));

        // 3. 停用或墓碑防重复
        DigitalMembership stopped = mem(3L, "Paused", 1L, "RECURRING", "MONTHLY", "AUTO_RENEW", "STOPPED", false);
        when(membershipMapper.findByIdForUpdate(3L)).thenReturn(stopped);
        assertEquals(0, service.autoRenewMembership(3L, LocalDate.of(2026, 12, 22)));
    }

    @Test
    void testUpdateAndDeleteRecordExpireDateSyncAndHighPrecisionFx() {
        MembershipService service = spy(new MembershipService(
                membershipMapper, recordMapper, categoryMapper, platformMapper,
                importSourceMapper, attachmentMapper, settingsService,
                new DictIconHelper(storagePathHelper), storagePathHelper,
                new MembershipCryptoHelper("", Map.of()), false
        ));

        // 1. 删除更早的 2024 历史记录，不应误扣 2026 当前有效期
        DigitalMembership m = mem(10L, "iCloud+", 1L, "RECURRING", "YEARLY", "PLANNED", null, true);
        m.setCurrentExpireDate(LocalDate.of(2026, 12, 31));
        MembershipRecord old2024 = rec(101L, 10L, "INITIAL", LocalDate.of(2024, 1, 1),
                LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31), "YEARLY", null,
                "100.00", "CNY", "1.000000", "100.00");
        old2024.setEnabled(true);
        old2024.setPeriodDays(366);
        MembershipRecord cur2026 = rec(102L, 10L, "RENEWAL", LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), "YEARLY", null,
                "100.00", "CNY", "1.000000", "100.00");
        cur2026.setEnabled(true);
        cur2026.setPeriodDays(365);

        List<MembershipRecord> store = new ArrayList<>(List.of(cur2026, old2024));
        when(membershipMapper.findByIdForUpdate(10L)).thenReturn(m);
        when(recordMapper.findByIdAndMembership(101L, 10L)).thenReturn(old2024);
        when(recordMapper.findByMembershipId(10L)).thenAnswer(inv -> new ArrayList<>(store));
        doAnswer(inv -> {
            Long rid = inv.getArgument(0);
            store.removeIf(item -> Objects.equals(item.getId(), rid));
            return 1;
        }).when(recordMapper).softDelete(anyLong());

        service.deleteRecord(10L, 101L);
        assertEquals(LocalDate.of(2026, 12, 31), m.getCurrentExpireDate());

        // 2. 平移唯一周期流水的起止日期（天数不变但到期日顺延）且有 +5 天手动补偿 -> 正确平移并保留 +5 天
        m.setCurrentExpireDate(LocalDate.of(2027, 1, 5)); // 2026-12-31 + 5 天补偿
        when(recordMapper.findByIdAndMembership(102L, 10L)).thenReturn(cur2026);
        ObjectMapper om = new ObjectMapper();
        var shiftBody = om.createObjectNode()
                .put("periodStart", "2026-06-01")
                .put("periodEnd", "2027-05-31")
                .put("billingCycleSnapshot", "YEARLY");
        service.updateRecord(10L, 102L, shiftBody);
        assertEquals(LocalDate.of(2027, 6, 5), m.getCurrentExpireDate());
        assertEquals("YEARLY", cur2026.getBillingCycleSnapshot());

        // 2b. 若此前手动缩短过有效期（manualOffset < 0），更新流水周期后应直接以新 maxAfter 为准（不叠加负向偏移）
        m.setCurrentExpireDate(LocalDate.of(2027, 5, 20)); // 比当前 maxBefore(2027-05-31) 早 11 天
        var extendBody = om.createObjectNode()
                .put("periodStart", "2026-06-01")
                .put("periodEnd", "2027-06-30")
                .put("billingCycleSnapshot", "CUSTOM");
        service.updateRecord(10L, 102L, extendBody);
        assertEquals(LocalDate.of(2027, 6, 30), m.getCurrentExpireDate());

        // 3. 将唯一 RENEWAL 改为不顺延周期的 UPGRADE -> 清空 currentExpireDate（修正 wasAdvancing 顺序 bug）
        var downgradeBody = om.createObjectNode()
                .put("recordType", "UPGRADE")
                .put("extendsPeriod", false);
        service.updateRecord(10L, 102L, downgradeBody);
        assertNull(m.getCurrentExpireDate());

        // 4. 实时汇率弱币种精度（<1 保留 6 位，>=1 保留 4 位）及日元高精度自动续费
        assertEquals(new BigDecimal("0.000457"), MembershipService.normalizeLiveRate(new BigDecimal("0.0004567")));
        assertEquals(new BigDecimal("0.046812"), MembershipService.normalizeLiveRate(new BigDecimal("0.0468123")));
        assertEquals(new BigDecimal("7.2531"), MembershipService.normalizeLiveRate(new BigDecimal("7.25314")));

        DigitalMembership jpyMem = mem(20L, "Pixiv", 1L, "RECURRING", "MONTHLY", "AUTO_RENEW", null, true);
        MembershipRecord jpyPrev = rec(201L, 20L, "INITIAL", LocalDate.of(2026, 11, 20),
                LocalDate.of(2026, 11, 20), LocalDate.of(2026, 12, 19), "MONTHLY", null,
                "10000.00", "JPY", "0.046800", "468.00");
        List<MembershipRecord> jpyStore = new ArrayList<>(List.of(jpyPrev));
        when(membershipMapper.findByIdForUpdate(20L)).thenReturn(jpyMem);
        when(recordMapper.findByMembershipId(20L)).thenAnswer(inv -> new ArrayList<>(jpyStore));
        when(recordMapper.findBySourceRecordKey("auto-renew:20:2026-12-20")).thenReturn(null);
        doAnswer(inv -> {
            MembershipRecord inserted = inv.getArgument(0);
            inserted.setId(299L);
            jpyStore.add(inserted);
            return 1;
        }).when(recordMapper).insert(any(MembershipRecord.class));
        doReturn(new ExchangeRateDTO("JPY", new BigDecimal("0.0468"), "open.er-api.com", "now"))
                .when(service).fetchExchangeRate("JPY");

        int jpyCreated = service.autoRenewMembership(20L, LocalDate.of(2026, 12, 22));
        assertEquals(1, jpyCreated);
        assertEquals(new BigDecimal("0.046800"), jpyStore.get(1).getExchangeRate());
        assertEquals(new BigDecimal("468.00"), jpyStore.get(1).getAmountCny());
    }

    @Test
    void testP1ExportAllKeywordUsePlatformCreateRecordMutexPutCleanupAndIdempotency() {
        MembershipService service = new MembershipService(
                membershipMapper, recordMapper, categoryMapper, platformMapper,
                importSourceMapper, attachmentMapper, settingsService,
                new DictIconHelper(storagePathHelper), storagePathHelper,
                new MembershipCryptoHelper("", Map.of()), false
        );

        // 1. export() 解除 100 条截断，导出全部 125 条符合条件会员
        when(categoryMapper.findAll()).thenReturn(List.of());
        when(settingsService.getDefaultRemindDays()).thenReturn(30);
        List<DigitalMembership> many = new ArrayList<>();
        for (int i = 1; i <= 125; i++) {
            DigitalMembership item = mem((long) i, "会员-" + i, null, "PERMANENT", "NONE", "NONE", null, false);
            if (i == 42) item.setUsePlatform("macOS / iOS / VisionOS");
            many.add(item);
        }
        when(membershipMapper.findAllActive()).thenReturn(many);
        when(recordMapper.findByMembershipIds(anyList())).thenReturn(List.of());

        DataExportDTO exportJson = service.export("json", "memberships", null, null, null);
        assertInstanceOf(List.class, exportJson.content());
        assertEquals(125, ((List<?>) exportJson.content()).size());

        // 2. matchesKeyword() 匹配 usePlatform
        var searchPage = service.list("visionos", null, null, null, null, null, null, null, null, false, false, null, null, 1, 20);
        assertEquals(1, searchPage.total());
        assertEquals(42L, searchPage.items().get(0).id());

        // 3. createRecord()：updateRenewalIntent=AUTO_RENEW 与已有未启用周期流水或本笔未启用周期流水互斥
        DigitalMembership recMem = mem(300L, "Notion", null, "RECURRING", "MONTHLY", "PLANNED", null, true);
        MembershipRecord disabledRec = rec(301L, 300L, "RENEWAL", LocalDate.of(2026, 12, 1),
                null, null, "MONTHLY", null, "50.00", "CNY", "1.000000", "50.00");
        disabledRec.setEnabled(false);
        disabledRec.setPeriodDays(30);
        when(membershipMapper.findByIdForUpdate(300L)).thenReturn(recMem);
        when(recordMapper.findByMembershipId(300L)).thenReturn(List.of(disabledRec));

        var enabledRenewalReq = new com.digiledger.backend.model.dto.membership.MembershipRequests.RecordCreateRequest(
                null, "RENEWAL", null, null,
                LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 20), LocalDate.of(2027, 1, 19),
                null, "MONTHLY", false, true, LocalDate.of(2026, 12, 20), true, null,
                new BigDecimal("50.00"), "CNY", null, null, null, null, null,
                null, false, "AUTO_RENEW", false, null
        );
        BizException mutexEx1 = assertThrows(BizException.class, () -> service.createRecord(300L, enabledRenewalReq));
        assertEquals(ErrorCode.VALIDATION_ERROR, mutexEx1.getErrorCode());
        verify(membershipMapper, never()).updateIntent(300L, "AUTO_RENEW");

        // 本笔新建记录本身为未启用周期流水且同时要求开启 AUTO_RENEW -> 同样拒绝
        when(recordMapper.findByMembershipId(300L)).thenReturn(List.of());
        var disabledRenewalReq = new com.digiledger.backend.model.dto.membership.MembershipRequests.RecordCreateRequest(
                null, "RENEWAL", null, null,
                LocalDate.of(2026, 12, 20), null, null,
                30, "MONTHLY", false, false, null, true, null,
                new BigDecimal("50.00"), "CNY", null, null, null, null, null,
                null, false, "AUTO_RENEW", false, null
        );
        BizException mutexEx2 = assertThrows(BizException.class, () -> service.createRecord(300L, disabledRenewalReq));
        assertEquals(ErrorCode.VALIDATION_ERROR, mutexEx2.getErrorCode());
        verify(membershipMapper, never()).updateIntent(300L, "AUTO_RENEW");

        // 4. update()：billingCycle 切为非 CUSTOM 清空 cycleDays；billingType 切为非 RECURRING 关闭 remindEnabled 并清空 remindDays
        DigitalMembership customMem = mem(400L, "CustomSub", null, "RECURRING", "CUSTOM", "PLANNED", null, true);
        customMem.setCycleDays(45);
        customMem.setRemindDays(14);
        when(membershipMapper.findByIdForUpdate(400L)).thenReturn(customMem);
        when(recordMapper.findByMembershipId(400L)).thenReturn(List.of());

        ObjectMapper om = new ObjectMapper();
        service.update(400L, om.createObjectNode().put("billingCycle", "MONTHLY"));
        assertEquals("MONTHLY", customMem.getBillingCycle());
        assertNull(customMem.getCycleDays());

        service.update(400L, om.createObjectNode().put("billingType", "PERMANENT").put("remindEnabled", true).put("remindDays", 7));
        assertEquals("PERMANENT", customMem.getBillingType());
        assertFalse(Boolean.TRUE.equals(customMem.getRemindEnabled()));
        assertNull(customMem.getRemindDays());

        // 5. insertRecordInternal()：clientRequestId 查重时校验 membershipId 与 clientRequestHash 一致性
        DigitalMembership idemMem = mem(500L, "IdemSub", null, "PERMANENT", "NONE", "NONE", null, false);
        when(membershipMapper.findByIdForUpdate(500L)).thenReturn(idemMem);
        MembershipRecord existingSame = rec(501L, 500L, "INITIAL", LocalDate.of(2026, 12, 20),
                null, null, null, null, "99.00", "CNY", "1.000000", "99.00");
        existingSame.setClientRequestId("req-idem-1");
        existingSame.setClientRequestHash(MembershipDomainSupport.sha256("500|INITIAL|2026-12-20|99.00"));
        when(recordMapper.findByClientRequestId("req-idem-1")).thenReturn(existingSame);

        var sameReq = new com.digiledger.backend.model.dto.membership.MembershipRequests.RecordCreateRequest(
                "req-idem-1", "INITIAL", null, null,
                LocalDate.of(2026, 12, 20), null, null,
                null, null, false, true, null, true, null,
                new BigDecimal("99.00"), "CNY", null, null, null, null, null,
                null, false, null, false, null
        );
        assertEquals(501L, service.createRecord(500L, sameReq));

        // 金额不同（hash 不一致）-> 抛 MEMBERSHIP_IDEMPOTENCY_CONFLICT
        var diffAmountReq = new com.digiledger.backend.model.dto.membership.MembershipRequests.RecordCreateRequest(
                "req-idem-1", "INITIAL", null, null,
                LocalDate.of(2026, 12, 20), null, null,
                null, null, false, true, null, true, null,
                new BigDecimal("199.00"), "CNY", null, null, null, null, null,
                null, false, null, false, null
        );
        BizException idemEx1 = assertThrows(BizException.class, () -> service.createRecord(500L, diffAmountReq));
        assertEquals(ErrorCode.MEMBERSHIP_IDEMPOTENCY_CONFLICT, idemEx1.getErrorCode());

        // membershipId 不同 -> 抛 MEMBERSHIP_IDEMPOTENCY_CONFLICT
        DigitalMembership otherMem = mem(501L, "OtherSub", null, "PERMANENT", "NONE", "NONE", null, false);
        when(membershipMapper.findByIdForUpdate(501L)).thenReturn(otherMem);
        BizException idemEx2 = assertThrows(BizException.class, () -> service.createRecord(501L, sameReq));
        assertEquals(ErrorCode.MEMBERSHIP_IDEMPOTENCY_CONFLICT, idemEx2.getErrorCode());
    }

    @Test
    void testNoticeOnlyFilterAndAnnualAnalysisSummary() {
        MembershipService service = new MembershipService(
                membershipMapper, recordMapper, categoryMapper, platformMapper,
                importSourceMapper, attachmentMapper, settingsService,
                new DictIconHelper(storagePathHelper), storagePathHelper,
                new MembershipCryptoHelper("", Map.of()), false
        );

        when(categoryMapper.findAll()).thenReturn(List.of(cat(1L, "ai", "AI 类", "#B7FF3C")));
        when(settingsService.getDefaultRemindDays()).thenReturn(30);

        LocalDate today = MembershipDomainSupport.todayShanghai();
        int curYear = today.getYear();

        DigitalMembership dueSoon = mem(601L, "ChatGPT Plus", 1L, "RECURRING", "MONTHLY", "AUTO_RENEW", null, true);
        dueSoon.setCurrentExpireDate(today.plusDays(10));
        DigitalMembership customDue = mem(602L, "Cursor Pro", 1L, "RECURRING", "YEARLY", "PLANNED", null, true);
        customDue.setRemindDays(60);
        customDue.setCurrentExpireDate(today.plusDays(45)); // 自定义 60 天阈值命中待关注
        DigitalMembership farFuture = mem(603L, "88VIP", 1L, "RECURRING", "YEARLY", "AUTO_RENEW", null, true);
        farFuture.setCurrentExpireDate(today.plusDays(200));

        List<MembershipRecord> recs = List.of(
                rec(701L, 601L, "RENEWAL", LocalDate.of(curYear, 6, 1), LocalDate.of(curYear, 6, 1), today.plusDays(10), "MONTHLY", null, "145.00", "CNY", "1.000000", "145.00"),
                rec(702L, 601L, "RENEWAL", LocalDate.of(curYear - 1, 6, 1), LocalDate.of(curYear - 1, 6, 1), LocalDate.of(curYear - 1, 7, 1), "MONTHLY", null, "100.00", "CNY", "1.000000", "100.00"),
                rec(703L, 602L, "INITIAL", LocalDate.of(curYear, 2, 1), LocalDate.of(curYear, 2, 1), today.plusDays(45), "YEARLY", null, "300.00", "CNY", "1.000000", "300.00")
        );
        when(membershipMapper.findAllActive()).thenReturn(List.of(dueSoon, customDue, farFuture));
        when(recordMapper.findByMembershipIds(anyList())).thenReturn(recs);

        // noticeOnly=true 精确命中 2 条（含自定义 60 天阈值）并按到期日升序
        var noticePage = service.list(null, null, null, null, null, null, null, null, null, true, false, false, null, null, 1, 20);
        assertEquals(2, noticePage.total());
        assertEquals(601L, noticePage.items().get(0).id());
        assertEquals(602L, noticePage.items().get(1).id());

        // summary 年度分析校验
        SummaryDTO sum = service.summary(null, null, null, null, "year", curYear);
        assertNotNull(sum.annualAnalysis());
        assertEquals(curYear, sum.annualAnalysis().year());
        assertEquals(new BigDecimal("445.00"), sum.annualAnalysis().totalSpendCny());
        assertEquals(new BigDecimal("100.00"), sum.annualAnalysis().prevYearSpendCny());
        assertEquals(new BigDecimal("345.0"), sum.annualAnalysis().yoyChangeRate());
        assertEquals(2, sum.annualAnalysis().recordCount());
        assertEquals(2, sum.annualAnalysis().membershipCount());
        assertEquals(1, sum.annualAnalysis().newMembershipCount());
        assertEquals(new BigDecimal("145.00"), sum.annualAnalysis().renewalSpendCny());
        assertEquals(new BigDecimal("300.00"), sum.annualAnalysis().initialSpendCny());
        assertEquals(2, sum.annualAnalysis().topMemberships().size());
        assertEquals(602L, sum.annualAnalysis().topMemberships().get(0).id());
        assertEquals(new BigDecimal("300.00"), sum.annualAnalysis().topMemberships().get(0).spendCny());
    }

    @Test
    void testRechargeBalanceAutoDeductManualEditAndOneTimeBehavior() {
        MembershipService service = new MembershipService(
                membershipMapper, recordMapper, categoryMapper, platformMapper,
                importSourceMapper, attachmentMapper, settingsService,
                new DictIconHelper(storagePathHelper), storagePathHelper,
                new MembershipCryptoHelper("", Map.of()), false
        );

        DigitalMembership ds = mem(801L, "DeepSeek API", 1L, "RECHARGE", "NONE", "NONE", null, false);
        ds.setRemainingBalance(new BigDecimal("50.00"));
        MembershipRecord r1 = rec(901L, 801L, "INITIAL", LocalDate.of(2026, 10, 1), null, null, null, null,
                "50.00", "CNY", "1.000000", "50.00");
        List<MembershipRecord> store = new ArrayList<>(List.of(r1));
        when(membershipMapper.findByIdForUpdate(801L)).thenReturn(ds);
        when(recordMapper.findByMembershipId(801L)).thenAnswer(inv -> new ArrayList<>(store));
        when(recordMapper.findByIdAndMembership(anyLong(), eq(801L))).thenAnswer(inv -> {
            Long rid = inv.getArgument(0);
            return store.stream().filter(x -> Objects.equals(x.getId(), rid)).findFirst().orElse(null);
        });
        doAnswer(inv -> {
            MembershipRecord inserted = inv.getArgument(0);
            inserted.setId(902L);
            store.add(inserted);
            return 1;
        }).when(recordMapper).insert(any(MembershipRecord.class));
        doAnswer(inv -> {
            Long rid = inv.getArgument(0);
            LocalDate d = inv.getArgument(1);
            store.stream().filter(x -> Objects.equals(x.getId(), rid)).forEach(x -> x.setExhaustedDate(d));
            return 1;
        }).when(recordMapper).updateExhaustedDate(anyLong(), any());

        // 1. 新增充值自动累加余额（50 + 50 = 100）
        var topupReq = new com.digiledger.backend.model.dto.membership.MembershipRequests.RecordCreateRequest(
                null, "TOPUP", "API 充值", null,
                LocalDate.of(2026, 11, 1), null, null, null, null,
                false, true, null, true, null,
                new BigDecimal("50.00"), "CNY", null, null, null, null, null,
                null, false, null, false, null
        );
        service.createRecord(801L, topupReq);
        assertEquals(new BigDecimal("100.00"), ds.getRemainingBalance());

        // 2. 手动修改余额不能小于 0
        assertThrows(BizException.class, () -> service.updateBalance(801L,
                new com.digiledger.backend.model.dto.membership.MembershipRequests.BalanceRequest(new BigDecimal("-1.00"), false)));

        // 手动改为 62.50
        var snap1 = service.updateBalance(801L,
                new com.digiledger.backend.model.dto.membership.MembershipRequests.BalanceRequest(new BigDecimal("62.50"), false));
        assertEquals(new BigDecimal("62.50"), snap1.remainingBalance());
        assertEquals("ACTIVE", snap1.status());

        // 3. 标记第 1 笔用完（未显式传余额）：自动扣减 50 -> 12.50
        ObjectMapper om = new ObjectMapper();
        var snap2 = service.exhaustRecord(801L, 901L, om.createObjectNode().put("exhaustedDate", "2026-11-10"));
        assertEquals(new BigDecimal("12.50"), snap2.remainingBalance());
        assertEquals("ACTIVE", snap2.status());

        // 4. 标记最后 1 笔用完：全部用完自动归零为 0.00 且状态切为 EXHAUSTED
        var snap3 = service.exhaustRecord(801L, 902L, om.createObjectNode().put("exhaustedDate", "2026-12-01"));
        assertEquals(new BigDecimal("0.00"), snap3.remainingBalance());
        assertEquals("EXHAUSTED", snap3.status());

        // 5. 撤销第 2 笔用完：自动加回 50.00 且恢复 ACTIVE
        var snap4 = service.exhaustRecord(801L, 902L, om.createObjectNode().putNull("exhaustedDate"));
        assertEquals(new BigDecimal("50.00"), snap4.remainingBalance());
        assertEquals("ACTIVE", snap4.status());

        // 6. 手动归零并勾选同步标记进行中记录用完
        var snap5 = service.updateBalance(801L,
                new com.digiledger.backend.model.dto.membership.MembershipRequests.BalanceRequest(BigDecimal.ZERO, true));
        assertEquals(new BigDecimal("0.00"), snap5.remainingBalance());
        assertEquals("EXHAUSTED", snap5.status());

        // 7. 单次购买(ONE_TIME)不支持标记用完，也不返回 oneTimeStats
        DigitalMembership oneTime = mem(802L, "极客时间课程", 2L, "ONE_TIME", "NONE", "NONE", null, false);
        when(membershipMapper.findByIdForUpdate(802L)).thenReturn(oneTime);
        when(membershipMapper.findById(802L)).thenReturn(oneTime);
        when(recordMapper.findByMembershipId(802L)).thenReturn(List.of(
                rec(910L, 802L, "INITIAL", LocalDate.of(2026, 11, 11), null, null, null, null, "129.00", "CNY", "1.000000", "129.00")
        ));
        when(settingsService.getDefaultRemindDays()).thenReturn(30);
        assertThrows(BizException.class, () -> service.exhaustRecord(802L, 910L, om.createObjectNode().put("exhaustedDate", "2026-12-01")));
        var otDetail = service.detail(802L);
        assertNull(otDetail.oneTimeStats());
        assertNull(otDetail.remainingBalance());
        assertEquals(new BigDecimal("129.00"), otDetail.totalSpendCny());
    }

    private DictMembershipCategory cat(Long id, String code, String name, String color) {
        DictMembershipCategory c = new DictMembershipCategory();
        c.setId(id); c.setCode(code); c.setName(name); c.setColor(color); c.setSort(id.intValue());
        return c;
    }

    private DigitalMembership mem(Long id, String name, Long catId, String bt, String bc, String intent, String manual, boolean remind) {
        DigitalMembership m = new DigitalMembership();
        m.setId(id); m.setName(name); m.setCategoryId(catId); m.setBillingType(bt);
        m.setBillingCycle(bc); m.setRenewalIntent(intent); m.setManualStatus(manual);
        m.setRemindEnabled(remind); m.setDeleted(false);
        return m;
    }

    private MembershipRecord rec(Long id, Long mid, String type, LocalDate pd, LocalDate ps, LocalDate pe,
                                 String snap, LocalDate ex, String orig, String cur, String rate, String cny) {
        MembershipRecord r = new MembershipRecord();
        r.setId(id); r.setMembershipId(mid); r.setRecordType(type); r.setPurchaseDate(pd);
        r.setPeriodStart(ps); r.setPeriodEnd(pe); r.setBillingCycleSnapshot(snap); r.setExhaustedDate(ex);
        r.setOriginalAmount(orig == null ? null : new BigDecimal(orig));
        r.setCurrency(cur);
        r.setExchangeRate(rate == null ? null : new BigDecimal(rate));
        r.setAmountCny(cny == null ? null : new BigDecimal(cny));
        return r;
    }
}

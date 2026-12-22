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

        // 一次性全部用完 -> EXHAUSTED；撤销一笔 -> ACTIVE
        DigitalMembership ot = new DigitalMembership();
        ot.setBillingType("ONE_TIME");
        MembershipRecord r1 = new MembershipRecord();
        r1.setRecordType("TOPUP");
        r1.setExhaustedDate(LocalDate.of(2026, 10, 23));
        assertEquals("EXHAUSTED", MembershipDomainSupport.deriveStatus(ot, List.of(r1), today));
        r1.setExhaustedDate(null);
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
        DigitalMembership m2 = mem(102L, "DeepSeek API", 1L, "ONE_TIME", "NONE", "NONE", null, false);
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

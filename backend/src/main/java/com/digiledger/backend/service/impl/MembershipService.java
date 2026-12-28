package com.digiledger.backend.service.impl;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.mapper.*;
import com.digiledger.backend.model.dto.export.DataExportDTO;
import com.digiledger.backend.model.dto.membership.MembershipRequests.*;
import com.digiledger.backend.model.dto.membership.MembershipResponses.*;
import com.digiledger.backend.model.entity.*;
import com.digiledger.backend.model.enums.*;
import com.digiledger.backend.util.DictIconHelper;
import com.digiledger.backend.util.MembershipCryptoHelper;
import com.digiledger.backend.util.SafeUrlValidator;
import com.digiledger.backend.util.StoragePathHelper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import static com.digiledger.backend.service.impl.MembershipDomainSupport.*;

/**
 * 数字会员核心业务服务。
 *
 * <p>覆盖档案/流水 CRUD、行锁事务回算、状态派生真值表、提醒分级、独立汇总统计、
 * 激活码安全揭示（限流 + 脱敏审计）、受控幂等导入与防公式注入导出。</p>
 */
@Service
public class MembershipService {

    private static final Logger log = LoggerFactory.getLogger(MembershipService.class);
    private static final int REVEAL_LIMIT_PER_MIN = 10;
    private static final Set<String> FALLBACK_QUICK_PROVIDERS = Set.of(
            "WECHAT", "ALIPAY", "GOOGLE", "GITHUB", "TELEGRAM", "OTHER"
    );
    private static final Set<String> ALLOWED_UPDATE_FIELDS = Set.of(
            "name", "categoryId", "billingType", "billingCycle", "cycleDays", "usePlatform", "accountHint",
            "loginAccount", "loginEmail", "loginPhone", "quickLoginProviders", "quickLoginOther",
            "seatLimit", "icon", "licenseKey", "websiteUrl", "externalNoteUrl",
            "description", "notes", "currentExpireDate", "longTermUntil", "remainingBalance", "remindEnabled", "remindDays"
    );
    private static final Set<String> ALLOWED_RECORD_UPDATE_FIELDS = Set.of(
            "recordType", "planName", "platformId", "purchaseDate", "periodStart", "periodEnd",
            "periodDays", "billingCycleSnapshot", "extendsPeriod", "isEnabled", "activatedDate",
            "exhaustedDate", "originalAmount", "currency", "exchangeRate",
            "amountCny", "orderNo", "purchaseUrl", "notes", "isCorrection"
    );

    private final DigitalMembershipMapper membershipMapper;
    private final MembershipRecordMapper recordMapper;
    private final DictMembershipCategoryMapper categoryMapper;
    private final DictPlatformMapper platformMapper;
    private final MembershipImportSourceMapper importSourceMapper;
    private final FileAttachmentMapper attachmentMapper;
    private final MembershipSettingsService settingsService;
    private final DictIconHelper dictIconHelper;
    private final StoragePathHelper storagePathHelper;
    private final MembershipCryptoHelper cryptoHelper;
    private final boolean importEnabled;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private DictMembershipQuickLoginMapper quickLoginMapper;

    /** 按会话 ID 的激活码揭示简易滑窗限流（每分钟 10 次）。 */
    private final Map<String, Deque<Long>> revealHits = new ConcurrentHashMap<>();

    /** 实时汇率缓存（1 小时 TTL），避免每次切换币种重复请求外网。 */
    private record CachedRate(ExchangeRateDTO dto, long expiresAtMs) {}
    private static final long FX_CACHE_TTL_MS = 3_600_000L;
    private final Map<String, CachedRate> fxCache = new ConcurrentHashMap<>();
    private final HttpClient fxHttp = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private final ObjectMapper fxMapper = new ObjectMapper();

    public MembershipService(DigitalMembershipMapper membershipMapper,
                             MembershipRecordMapper recordMapper,
                             DictMembershipCategoryMapper categoryMapper,
                             DictPlatformMapper platformMapper,
                             MembershipImportSourceMapper importSourceMapper,
                             FileAttachmentMapper attachmentMapper,
                             MembershipSettingsService settingsService,
                             DictIconHelper dictIconHelper,
                             StoragePathHelper storagePathHelper,
                             MembershipCryptoHelper cryptoHelper,
                             @Value("${DL_MEMBERSHIP_IMPORT_ENABLED:false}") boolean importEnabled) {
        this.membershipMapper = membershipMapper;
        this.recordMapper = recordMapper;
        this.categoryMapper = categoryMapper;
        this.platformMapper = platformMapper;
        this.importSourceMapper = importSourceMapper;
        this.attachmentMapper = attachmentMapper;
        this.settingsService = settingsService;
        this.dictIconHelper = dictIconHelper;
        this.storagePathHelper = storagePathHelper;
        this.cryptoHelper = cryptoHelper;
        this.importEnabled = importEnabled;
    }

    // ───────────────────────── 实时汇率查询 ─────────────────────────

    public ExchangeRateDTO fetchExchangeRate(String rawCurrency) {
        String cur = rawCurrency == null ? "" : rawCurrency.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_CURRENCIES.contains(cur)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "不支持的币种：" + cur);
        }
        if ("CNY".equals(cur)) {
            return new ExchangeRateDTO("CNY", new BigDecimal("1.00"), "local", Instant.now().toString());
        }
        long now = System.currentTimeMillis();
        CachedRate cached = fxCache.get(cur);
        if (cached != null && cached.expiresAtMs() > now) {
            return cached.dto();
        }
        CachedRate updated = fxCache.compute(cur, (key, existing) -> {
            long ts = System.currentTimeMillis();
            if (existing != null && existing.expiresAtMs() > ts) {
                return existing;
            }
            ExchangeRateDTO fetched = queryErApi(key);
            if (fetched == null) {
                fetched = queryJsdelivrCurrencyApi(key);
            }
            if (fetched == null) {
                return existing;
            }
            return new CachedRate(fetched, ts + FX_CACHE_TTL_MS);
        });
        if (updated == null || updated.expiresAtMs() <= System.currentTimeMillis()) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "实时汇率暂不可用，请手动输入");
        }
        return updated.dto();
    }

    /** 统一实时汇率精度：小于 1 的弱币种（如 JPY/TWD/KRW）保留 6 位小数消除精度盲区，其余保留 4 位小数。 */
    static BigDecimal normalizeLiveRate(BigDecimal raw) {
        if (raw == null || raw.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        int scale = raw.compareTo(BigDecimal.ONE) < 0 ? 6 : 4;
        return raw.setScale(scale, RoundingMode.HALF_UP);
    }

    private ExchangeRateDTO queryErApi(String cur) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://open.er-api.com/v6/latest/" + cur))
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", "DigiLedger/2.9")
                    .GET()
                    .build();
            HttpResponse<String> resp = fxHttp.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return null;
            JsonNode root = fxMapper.readTree(resp.body());
            JsonNode cny = root.path("rates").path("CNY");
            if (!cny.isNumber() || cny.decimalValue().compareTo(BigDecimal.ZERO) <= 0) return null;
            BigDecimal rate = normalizeLiveRate(cny.decimalValue());
            if (rate == null || rate.compareTo(BigDecimal.ZERO) <= 0) return null;
            String updated = root.path("time_last_update_utc").asText(Instant.now().toString());
            return new ExchangeRateDTO(cur, rate, "open.er-api.com", updated);
        } catch (Exception ex) {
            log.debug("FX er-api lookup failed for {}", cur, ex);
            return null;
        }
    }

    private ExchangeRateDTO queryJsdelivrCurrencyApi(String cur) {
        try {
            String lower = cur.toLowerCase(Locale.ROOT);
            HttpRequest req = HttpRequest.newBuilder(
                            URI.create("https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/" + lower + ".json"))
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", "DigiLedger/2.9")
                    .GET()
                    .build();
            HttpResponse<String> resp = fxHttp.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return null;
            JsonNode root = fxMapper.readTree(resp.body());
            JsonNode cny = root.path(lower).path("cny");
            if (!cny.isNumber() || cny.decimalValue().compareTo(BigDecimal.ZERO) <= 0) return null;
            BigDecimal rate = normalizeLiveRate(cny.decimalValue());
            if (rate == null || rate.compareTo(BigDecimal.ZERO) <= 0) return null;
            String updated = root.path("date").asText(Instant.now().toString());
            return new ExchangeRateDTO(cur, rate, "currency-api", updated);
        } catch (Exception ex) {
            log.debug("FX jsdelivr lookup failed for {}", cur, ex);
            return null;
        }
    }

    // ───────────────────────── 到期自动续费 ─────────────────────────

    private static final int MAX_AUTO_RENEW_CATCHUP = 24;

    public List<Long> findDueAutoRenewMembershipIds(LocalDate today) {
        List<DigitalMembership> all = membershipMapper.findAllActive();
        Map<Long, List<MembershipRecord>> recordsMap = groupRecords(all);
        List<Long> due = new ArrayList<>();
        for (DigitalMembership m : all) {
            if (!"RECURRING".equals(m.getBillingType())) continue;
            if (!"AUTO_RENEW".equals(m.getRenewalIntent())) continue;
            if (m.getManualStatus() != null && !m.getManualStatus().isBlank()) continue;
            List<MembershipRecord> recs = recordsMap.getOrDefault(m.getId(), List.of());
            if (hasDisabledPeriodRecordInList(recs)) continue;
            LocalDate expire = effectiveExpireDate(m, recs);
            if (expire != null && expire.isBefore(today)) {
                due.add(m.getId());
            }
        }
        return due;
    }

    /**
     * 对单个开启自动续费的周期会员执行到期顺延与流水补记（调用方须在独立事务中执行）。
     * 返回实际新建的续费流水条数。
     */
    public int autoRenewMembership(Long membershipId, LocalDate today) {
        DigitalMembership m = membershipMapper.findByIdForUpdate(membershipId);
        if (m == null || Boolean.TRUE.equals(m.getDeleted())) return 0;
        if (!"RECURRING".equals(m.getBillingType())) return 0;
        if (!"AUTO_RENEW".equals(m.getRenewalIntent())) return 0;
        if (m.getManualStatus() != null && !m.getManualStatus().isBlank()) return 0;

        int created = 0;
        for (int step = 0; step < MAX_AUTO_RENEW_CATCHUP; step++) {
            List<MembershipRecord> recs = recordMapper.findByMembershipId(m.getId());
            if (hasDisabledPeriodRecordInList(recs)) break;
            LocalDate expire = effectiveExpireDate(m, recs);
            if (expire == null || !expire.isBefore(today)) break;

            LocalDate periodStart = expire.plusDays(1);
            LocalDate periodEnd = computeAutoRenewPeriodEnd(periodStart, m.getBillingCycle(), m.getCycleDays());
            if (periodEnd == null) break;

            String sourceKey = "auto-renew:" + m.getId() + ":" + periodStart;
            // 若存在同周期键（含软删除墓碑），停止顺延，避免重复扣费或复活用户已删记录。
            if (recordMapper.findBySourceRecordKey(sourceKey) != null) {
                log.debug("自动续费周期已存在（含已删墓碑），跳过：{}", sourceKey);
                break;
            }

            MembershipRecord template = findAutoRenewTemplateRecord(recs);
            String planName = template != null ? template.getPlanName() : null;
            Long platformId = template != null ? template.getPlatformId() : null;
            BigDecimal originalAmount = template != null ? template.getOriginalAmount() : null;
            String currency = (template != null && template.getCurrency() != null && !template.getCurrency().isBlank())
                    ? template.getCurrency().trim().toUpperCase(Locale.ROOT)
                    : "CNY";

            BigDecimal rate = null;
            BigDecimal amountCny = null;
            String note;
            if ("CNY".equals(currency) || originalAmount == null) {
                note = "系统自动续费（按" + cycleLabel(m.getBillingCycle()) + "）";
            } else {
                try {
                    ExchangeRateDTO fx = fetchExchangeRate(currency);
                    rate = fx.rate().setScale(6, RoundingMode.HALF_UP);
                    amountCny = originalAmount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
                    note = "系统自动续费（实时汇率 " + rate.stripTrailingZeros().toPlainString() + "，" + fx.source() + "）";
                } catch (Exception ex) {
                    BigDecimal fallbackRate = findLastExchangeRate(recs, currency);
                    if (fallbackRate != null) {
                        rate = fallbackRate.setScale(6, RoundingMode.HALF_UP);
                        amountCny = originalAmount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
                        note = "系统自动续费（实时查询失败，沿用上期汇率 " + rate.stripTrailingZeros().toPlainString() + "）";
                    } else {
                        note = "系统自动续费（实时查询失败且无上期汇率，待补汇率）";
                    }
                }
            }

            RecordCreateRequest recReq = new RecordCreateRequest(
                    null, "RENEWAL", planName, platformId,
                    periodStart, periodStart, periodEnd,
                    null, m.getBillingCycle(),
                    true, true, periodStart, true, null,
                    originalAmount, currency, rate, amountCny,
                    null, null, note,
                    null, false, null, false, sourceKey
            );
            insertRecordInternal(m, recReq, false);
            created++;
            log.info("已自动续费会员 id={} name={} 周期 {} ~ {}", m.getId(), m.getName(), periodStart, periodEnd);
        }
        return created;
    }

    private MembershipRecord findAutoRenewTemplateRecord(List<MembershipRecord> recs) {
        return recs.stream()
                .filter(r -> isPeriodAdvancingRecord(r) || r.getOriginalAmount() != null)
                .max(Comparator
                        .comparing((MembershipRecord r) -> r.getPeriodEnd() != null ? r.getPeriodEnd() : LocalDate.MIN)
                        .thenComparing(r -> r.getPurchaseDate() != null ? r.getPurchaseDate() : LocalDate.MIN)
                        .thenComparingLong(r -> r.getId() == null ? 0L : r.getId()))
                .orElse(null);
    }

    private BigDecimal findLastExchangeRate(List<MembershipRecord> recs, String currency) {
        return recs.stream()
                .filter(r -> currency.equalsIgnoreCase(r.getCurrency())
                        && r.getExchangeRate() != null
                        && r.getExchangeRate().compareTo(BigDecimal.ZERO) > 0)
                .max(Comparator
                        .comparing((MembershipRecord r) -> r.getPurchaseDate() != null ? r.getPurchaseDate() : LocalDate.MIN)
                        .thenComparingLong(r -> r.getId() == null ? 0L : r.getId()))
                .map(MembershipRecord::getExchangeRate)
                .orElse(null);
    }

    private Set<String> allowedQuickProviders() {
        if (quickLoginMapper != null) {
            List<com.digiledger.backend.model.entity.DictMembershipQuickLogin> rows = quickLoginMapper.findAll();
            if (rows != null && !rows.isEmpty()) {
                Set<String> codes = new LinkedHashSet<>();
                for (var row : rows) {
                    if (row.getCode() != null && !row.getCode().isBlank()) {
                        codes.add(row.getCode().trim().toUpperCase(Locale.ROOT));
                    }
                }
                if (!codes.isEmpty()) {
                    return codes;
                }
            }
        }
        return FALLBACK_QUICK_PROVIDERS;
    }

    private List<String> normalizeQuickProviders(List<String> raw) {
        if (raw == null || raw.isEmpty()) return List.of();
        Set<String> allowed = allowedQuickProviders();
        LinkedHashSet<String> set = new LinkedHashSet<>();
        for (String item : raw) {
            if (item == null || item.isBlank()) continue;
            String code = item.trim().toUpperCase(Locale.ROOT);
            if (!allowed.contains(code)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "不支持的快捷登录方式：" + code);
            }
            set.add(code);
        }
        return new ArrayList<>(set);
    }

    private String serializeQuickProviders(List<String> providers) {
        if (providers == null || providers.isEmpty()) return null;
        try {
            return fxMapper.writeValueAsString(providers);
        } catch (Exception ex) {
            return null;
        }
    }

    private List<String> parseQuickProviders(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            JsonNode node = fxMapper.readTree(json);
            if (!node.isArray()) return List.of();
            List<String> out = new ArrayList<>();
            for (JsonNode item : node) {
                if (item != null && item.isTextual()) {
                    String c = item.asText().trim().toUpperCase(Locale.ROOT);
                    if (!c.isEmpty() && !out.contains(c)) {
                        out.add(c);
                    }
                }
            }
            return out;
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String cycleLabel(String billingCycle) {
        return switch (billingCycle == null ? "" : billingCycle) {
            case "MONTHLY" -> "月";
            case "QUARTERLY" -> "季";
            case "YEARLY" -> "年";
            case "CUSTOM" -> "自定义周期";
            default -> "周期";
        };
    }

    // ───────────────────────── 列表与提醒 ─────────────────────────

    public PageDTO list(String q, Long categoryId, String billingType, String status, String statusIn,
                        String renewalIntent, Long platformId, String expireBucket, Integer withinDays,
                        boolean includeOverdue, boolean includeMuted, String sortBy, String sortOrder,
                        int page, int pageSize) {
        return list(q, categoryId, billingType, status, statusIn, renewalIntent, platformId,
                expireBucket, withinDays, false, includeOverdue, includeMuted, sortBy, sortOrder, page, pageSize);
    }

    public PageDTO list(String q, Long categoryId, String billingType, String status, String statusIn,
                        String renewalIntent, Long platformId, String expireBucket, Integer withinDays,
                        boolean noticeOnly, boolean includeOverdue, boolean includeMuted, String sortBy, String sortOrder,
                        int page, int pageSize) {
        if (page < 1) throw new BizException(ErrorCode.VALIDATION_ERROR, "page 必须 >= 1");
        if (pageSize < 1 || pageSize > 100) throw new BizException(ErrorCode.VALIDATION_ERROR, "pageSize 须在 1..100 之间");
        List<ListItemDTO> filtered = queryFilteredSorted(q, categoryId, billingType, status, statusIn,
                renewalIntent, platformId, expireBucket, withinDays, noticeOnly, includeOverdue, includeMuted, sortBy, sortOrder);
        LocalDate today = todayShanghai();
        int total = filtered.size();
        int from = Math.min((page - 1) * pageSize, total);
        int to = Math.min(from + pageSize, total);
        return new PageDTO(today, total, page, pageSize, filtered.subList(from, to));
    }

    private List<ListItemDTO> queryFilteredSorted(String q, Long categoryId, String billingType, String status, String statusIn,
                                                  String renewalIntent, Long platformId, String expireBucket, Integer withinDays,
                                                  boolean includeOverdue, boolean includeMuted, String sortBy, String sortOrder) {
        return queryFilteredSorted(q, categoryId, billingType, status, statusIn, renewalIntent, platformId,
                expireBucket, withinDays, false, includeOverdue, includeMuted, sortBy, sortOrder);
    }

    private List<ListItemDTO> queryFilteredSorted(String q, Long categoryId, String billingType, String status, String statusIn,
                                                  String renewalIntent, Long platformId, String expireBucket, Integer withinDays,
                                                  boolean noticeOnly, boolean includeOverdue, boolean includeMuted, String sortBy, String sortOrder) {
        if (expireBucket != null && !expireBucket.isBlank() && withinDays != null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "expireBucket 与 withinDays 不能同时传入");
        }
        if (withinDays != null && (withinDays < 1 || withinDays > 365)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "withinDays 须在 1..365 之间");
        }
        if (billingType != null && !billingType.isBlank()) parseEnum(MembershipBillingType.class, billingType, "billingType");
        if (status != null && !status.isBlank()) parseEnum(MembershipStatus.class, status, "status");
        if (renewalIntent != null && !renewalIntent.isBlank()) parseEnum(MembershipRenewalIntent.class, renewalIntent, "renewalIntent");
        if (expireBucket != null && !expireBucket.isBlank()
                && !Set.of("OVERDUE", "WITHIN_7", "WITHIN_30", "WITHIN_90", "LONG_TERM").contains(expireBucket)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "不支持的 expireBucket");
        }

        Set<String> statusInSet = new HashSet<>();
        if (statusIn != null && !statusIn.isBlank()) {
            for (String s : statusIn.split(",")) {
                if (!s.isBlank()) {
                    parseEnum(MembershipStatus.class, s.trim(), "statusIn");
                    statusInSet.add(s.trim());
                }
            }
        }

        LocalDate today = todayShanghai();
        int defaultRemindDays = settingsService.getDefaultRemindDays();
        Map<Long, DictMembershipCategory> catMap = categoryMap();
        List<DigitalMembership> all = membershipMapper.findAllActive();
        Map<Long, List<MembershipRecord>> recordsMap = groupRecords(all);

        String kw = (q == null || q.isBlank()) ? null : q.trim().toLowerCase(Locale.ROOT);
        List<ListItemDTO> filtered = new ArrayList<>();
        for (DigitalMembership m : all) {
            List<MembershipRecord> recs = recordsMap.getOrDefault(m.getId(), List.of());
            if (kw != null && !matchesKeyword(m, kw)) continue;
            if (categoryId != null) {
                if (categoryId == 0L ? m.getCategoryId() != null : !Objects.equals(m.getCategoryId(), categoryId)) continue;
            }
            if (billingType != null && !billingType.isBlank() && !billingType.equals(m.getBillingType())) continue;
            if (renewalIntent != null && !renewalIntent.isBlank() && !renewalIntent.equals(m.getRenewalIntent())) continue;
            if (platformId != null && recs.stream().noneMatch(r -> Objects.equals(r.getPlatformId(), platformId))) continue;

            ListItemDTO dto = toListItem(m, recs, catMap.get(m.getCategoryId()), today, defaultRemindDays);
            if (status != null && !status.isBlank() && !status.equals(dto.status())) continue;
            if (!statusInSet.isEmpty() && !statusInSet.contains(dto.status())) continue;
            if (noticeOnly && !(dto.isRemindEligible() && dto.daysRemaining() != null && dto.daysRemaining() <= dto.effectiveRemindDays())) {
                continue;
            }
            if (!matchesExpireFilter(dto, expireBucket, withinDays, includeOverdue, includeMuted)) continue;
            filtered.add(dto);
        }

        String effSortBy = (sortBy == null || sortBy.isBlank())
                ? (noticeOnly || (expireBucket != null && !expireBucket.isBlank()) || withinDays != null ? "expireDate" : "updatedAt")
                : sortBy;
        if (!Set.of("expireDate", "totalSpend", "firstPurchaseDate", "updatedAt").contains(effSortBy)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "不支持的 sortBy");
        }
        String effOrder = (sortOrder == null || sortOrder.isBlank())
                ? ("expireDate".equals(effSortBy) ? "asc" : "desc")
                : sortOrder.toLowerCase(Locale.ROOT);
        boolean asc = "asc".equals(effOrder);
        filtered.sort(buildComparator(effSortBy, asc));
        return filtered;
    }

    public ExpiringResponseDTO expiring(Integer withinDays, boolean includeOverdue, boolean includeMuted, int limit) {
        if (withinDays != null && (withinDays < 1 || withinDays > 365)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "withinDays 须在 1..365 之间");
        }
        if (limit < 1 || limit > 100) throw new BizException(ErrorCode.VALIDATION_ERROR, "limit 须在 1..100 之间");

        LocalDate today = todayShanghai();
        int defaultRemindDays = settingsService.getDefaultRemindDays();
        Map<Long, DictMembershipCategory> catMap = categoryMap();
        List<DigitalMembership> all = membershipMapper.findAllActive();
        Map<Long, List<MembershipRecord>> recordsMap = groupRecords(all);

        int noticeCount = 0, overdueCount = 0, urgentCount = 0, within30Count = 0, within90Count = 0, autoRenewUrgentCount = 0;
        List<ExpiringItemDTO> eligibleItems = new ArrayList<>();
        List<ExpiringItemDTO> mutedItems = new ArrayList<>();

        for (DigitalMembership m : all) {
            if (!MembershipBillingType.RECURRING.name().equals(m.getBillingType())) continue;
            List<MembershipRecord> recs = recordsMap.getOrDefault(m.getId(), List.of());
            LocalDate expire = effectiveExpireDate(m, recs);
            if (expire == null) continue;
            long days = ChronoUnit.DAYS.between(today, expire);
            boolean eligible = isRemindEligible(m, expire);
            int effDays = m.getRemindDays() != null ? m.getRemindDays() : defaultRemindDays;
            MembershipExpireLevel lvl = expireLevel(m, expire, today);
            MembershipRecord lastRec = recs.isEmpty() ? null : recs.get(0);
            ExpiringItemDTO item = new ExpiringItemDTO(
                    m.getId(), m.getName(),
                    m.getCategoryId() != null && catMap.containsKey(m.getCategoryId()) ? catMap.get(m.getCategoryId()).getName() : null,
                    m.getBillingCycle(), m.getRenewalIntent(),
                    m.getIcon(), DictIconHelper.toDisplayValue(m.getIcon(), storagePathHelper),
                    expire, days, lvl.name(),
                    lastRec == null ? null : lastRec.getAmountCny(),
                    lastRec == null ? null : lastRec.getCurrency(),
                    lastRec == null ? null : lastRec.getOriginalAmount()
            );

            if (eligible) {
                if (days < 0) overdueCount++;
                else if (days <= 7) urgentCount++;
                if (days >= 0 && days <= 30) within30Count++;
                if (days >= 0 && days <= 90) within90Count++;
                if (days <= 7 && MembershipRenewalIntent.AUTO_RENEW.name().equals(m.getRenewalIntent())) {
                    autoRenewUrgentCount++;
                }
                if (days <= effDays) noticeCount++;

                int window = withinDays != null ? withinDays : effDays;
                boolean inWindow = (includeOverdue && days < 0) || (days >= 0 && days <= window);
                if (inWindow) eligibleItems.add(item);
            } else if (includeMuted) {
                int window = withinDays != null ? withinDays : effDays;
                if ((includeOverdue && days < 0) || (days >= 0 && days <= window)) mutedItems.add(item);
            }
        }

        List<ExpiringItemDTO> combined = new ArrayList<>(eligibleItems);
        if (includeMuted) combined.addAll(mutedItems);
        combined.sort(Comparator.comparingLong(ExpiringItemDTO::daysRemaining).thenComparingLong(ExpiringItemDTO::id));
        if (combined.size() > limit) combined = combined.subList(0, limit);

        return new ExpiringResponseDTO(today, defaultRemindDays, noticeCount, overdueCount, urgentCount,
                within30Count, within90Count, autoRenewUrgentCount, combined);
    }

    // ───────────────────────── 详情与激活码揭示 ─────────────────────────

    public DetailDTO detail(Long id) {
        DigitalMembership m = membershipMapper.findById(id);
        if (m == null) throw new BizException(ErrorCode.MEMBERSHIP_NOT_FOUND);

        LocalDate today = todayShanghai();
        int defaultRemindDays = settingsService.getDefaultRemindDays();
        List<MembershipRecord> recs = recordMapper.findByMembershipId(id);
        DictMembershipCategory cat = m.getCategoryId() == null ? null : categoryMapper.findById(m.getCategoryId());
        ListItemDTO base = toListItem(m, recs, cat, today, defaultRemindDays);

        List<RecordDTO> recordDTOs = recs.stream().map(r -> toRecordDTO(m, r, today)).toList();
        OneTimeStatsDTO otStats = MembershipBillingType.RECHARGE.name().equals(m.getBillingType())
                ? computeOneTimeStats(recs, today) : null;
        boolean hasKey = m.getLicenseKeyEnc() != null && !m.getLicenseKeyEnc().isBlank();
        return new DetailDTO(
                base.id(), base.name(), base.categoryId(), base.categoryName(), base.categoryColor(),
                base.billingType(), base.billingCycle(), m.getCycleDays(),
                base.status(), base.manualStatus(), base.renewalIntent(),
                base.usePlatform(), m.getAccountHint(),
                m.getLoginAccount(), m.getLoginEmail(), m.getLoginPhone(),
                parseQuickProviders(m.getQuickLoginProviders()), m.getQuickLoginOther(),
                base.seatLimit(),
                hasKey, MembershipCryptoHelper.formatMask(hasKey, m.getLicenseKeyLast4()),
                base.icon(), base.iconUrl(), m.getWebsiteUrl(), m.getExternalNoteUrl(),
                m.getDescription(), m.getNotes(),
                base.firstPurchaseDate(), m.getLegacyFirstPurchaseDate(),
                base.currentExpireDate(), m.getLegacyExpireDate(), base.longTermUntil(),
                base.remainingBalance(), base.balanceCurrency(), base.balanceExchangeRate(),
                base.daysRemaining(), base.expireLevel(), base.isRemindEligible(),
                base.remindEnabled(), m.getRemindDays(), base.effectiveRemindDays(),
                base.totalSpendCny(), base.recordCount(), base.pendingFxRecordCount(),
                base.missingAmountRecordCount(), base.useMonths(), otStats, recordDTOs, base.updatedAt()
        );
    }

    public RevealDTO revealLicenseKey(Long id, String sessionKey) {
        enforceRevealRateLimit(sessionKey);
        DigitalMembership m = membershipMapper.findById(id);
        if (m == null) {
            log.info("membership_audit membershipId={} action=REVEAL_LICENSE result=NOT_FOUND", id);
            throw new BizException(ErrorCode.MEMBERSHIP_NOT_FOUND);
        }
        if (m.getLicenseKeyEnc() == null || m.getLicenseKeyEnc().isBlank()) {
            log.info("membership_audit membershipId={} action=REVEAL_LICENSE result=EMPTY", id);
            return new RevealDTO(null);
        }
        try {
            String plain = cryptoHelper.decrypt(m.getLicenseKeyEnc());
            log.info("membership_audit membershipId={} action=REVEAL_LICENSE result=OK", id);
            return new RevealDTO(plain);
        } catch (BizException ex) {
            log.warn("membership_audit membershipId={} action=REVEAL_LICENSE result=ERROR", id);
            throw ex;
        }
    }

    // ───────────────────────── 主档写操作 ─────────────────────────

    @Transactional(rollbackFor = Exception.class)
    public Long create(MembershipCreateRequest req) {
        String reqHash = req.clientRequestId() == null ? null : sha256(req.name() + "|" + req.billingType() + "|" + req.categoryId());
        if (req.clientRequestId() != null && !req.clientRequestId().isBlank()) {
            DigitalMembership dup = membershipMapper.findByClientRequestId(req.clientRequestId().trim());
            if (dup != null) {
                if (reqHash != null && !reqHash.equals(dup.getClientRequestHash())) {
                    throw new BizException(ErrorCode.MEMBERSHIP_IDEMPOTENCY_CONFLICT);
                }
                return dup.getId();
            }
        }

        String bt = req.billingType().trim().toUpperCase(Locale.ROOT);
        String cycle = (req.billingCycle() == null || req.billingCycle().isBlank())
                ? ("RECURRING".equals(bt) ? "MONTHLY" : "NONE")
                : req.billingCycle().trim().toUpperCase(Locale.ROOT);
        String intent = (req.renewalIntent() == null || req.renewalIntent().isBlank())
                ? ("RECURRING".equals(bt) ? "PLANNED" : "NONE")
                : req.renewalIntent().trim().toUpperCase(Locale.ROOT);
        String manualStatus = (req.manualStatus() == null || req.manualStatus().isBlank())
                ? null : req.manualStatus().trim().toUpperCase(Locale.ROOT);
        validateCombinations(bt, cycle, req.cycleDays(), intent, manualStatus);

        if (req.categoryId() != null && categoryMapper.findById(req.categoryId()) == null) {
            throw new BizException(ErrorCode.MEMBERSHIP_CATEGORY_NOT_FOUND);
        }

        DigitalMembership entity = new DigitalMembership();
        entity.setName(req.name().trim());
        entity.setCategoryId(req.categoryId());
        entity.setBillingType(bt);
        entity.setBillingCycle(cycle);
        entity.setCycleDays("CUSTOM".equals(cycle) ? req.cycleDays() : null);
        entity.setManualStatus(manualStatus);
        entity.setRenewalIntent(intent);
        entity.setUsePlatform(trimOrNull(req.usePlatform()));
        entity.setAccountHint(trimOrNull(req.accountHint()));
        entity.setLoginAccount(trimOrNull(req.loginAccount()));
        entity.setLoginEmail(trimOrNull(req.loginEmail()));
        entity.setLoginPhone(trimOrNull(req.loginPhone()));
        List<String> qp = normalizeQuickProviders(req.quickLoginProviders());
        entity.setQuickLoginProviders(serializeQuickProviders(qp));
        entity.setQuickLoginOther(qp.contains("OTHER") ? trimOrNull(req.quickLoginOther()) : null);
        entity.setSeatLimit(trimOrNull(req.seatLimit()));
        entity.setIcon(dictIconHelper.normalizeForStorage(req.icon(), "membership"));
        if (req.licenseKey() != null && !req.licenseKey().isBlank()) {
            entity.setLicenseKeyEnc(cryptoHelper.encrypt(req.licenseKey()));
            entity.setLicenseKeyLast4(MembershipCryptoHelper.extractLast4(req.licenseKey()));
        }
        entity.setWebsiteUrl(SafeUrlValidator.normalizeHttpUrlOrNull(req.websiteUrl(), "官网网址"));
        entity.setExternalNoteUrl(SafeUrlValidator.normalizeHttpUrlOrNull(req.externalNoteUrl(), "外部笔记链接"));
        entity.setDescription(trimOrNull(req.description()));
        entity.setNotes(req.notes());
        entity.setLegacyFirstPurchaseDate(req.legacyFirstPurchaseDate());
        entity.setLegacyExpireDate("RECURRING".equals(bt) ? req.legacyExpireDate() : null);
        entity.setLongTermUntil("PERMANENT".equals(bt) ? req.longTermUntil() : null);
        boolean explicitInitialBalance = "RECHARGE".equals(bt) && req.remainingBalance() != null;
        if ("RECHARGE".equals(bt)) {
            entity.setRemainingBalance(explicitInitialBalance
                    ? normalizeBalance(req.remainingBalance())
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        } else {
            entity.setRemainingBalance(null);
        }
        entity.setRemindEnabled("RECURRING".equals(bt) && (req.remindEnabled() == null || req.remindEnabled()));
        entity.setRemindDays("RECURRING".equals(bt) ? req.remindDays() : null);
        entity.setClientRequestId(trimOrNull(req.clientRequestId()));
        entity.setClientRequestHash(reqHash);

        try {
            membershipMapper.insert(entity);
        } catch (DuplicateKeyException ex) {
            if (entity.getClientRequestId() != null) {
                DigitalMembership dup = membershipMapper.findByClientRequestId(entity.getClientRequestId());
                if (dup != null) return dup.getId();
            }
            throw ex;
        }

        if (req.initialRecord() != null) {
            insertRecordInternal(entity, req.initialRecord(), false, !explicitInitialBalance);
        } else {
            recomputeDates(entity);
        }
        return entity.getId();
    }

    /** 普通 PUT：严格三态清空 + 拒绝未知字段及 billingType/manualStatus/renewalIntent。 */
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, JsonNode body) {
        if (body == null || !body.isObject() || body.isEmpty()) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "请求体不能为空");
        }
        Iterator<String> fieldNames = body.fieldNames();
        while (fieldNames.hasNext()) {
            String f = fieldNames.next();
            if (!ALLOWED_UPDATE_FIELDS.contains(f)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "不支持通过 PUT 修改字段：" + f);
            }
        }
        DigitalMembership m = membershipMapper.findByIdForUpdate(id);
        if (m == null) throw new BizException(ErrorCode.MEMBERSHIP_NOT_FOUND);

        if (body.has("name")) {
            if (body.get("name").isNull() || body.get("name").asText().isBlank()) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "会员名称不能为空");
            }
            m.setName(body.get("name").asText().trim());
        }
        if (body.has("categoryId")) {
            Long cid = body.get("categoryId").isNull() ? null : body.get("categoryId").asLong();
            if (cid != null && categoryMapper.findById(cid) == null) throw new BizException(ErrorCode.MEMBERSHIP_CATEGORY_NOT_FOUND);
            m.setCategoryId(cid);
        }
        String prevBillingType = m.getBillingType();
        if (body.has("billingType") && !body.get("billingType").isNull()) {
            String nextType = body.get("billingType").asText().trim().toUpperCase(Locale.ROOT);
            if (!Set.of("PERMANENT", "RECURRING", "ONE_TIME", "RECHARGE").contains(nextType)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "不支持的计费类型：" + nextType);
            }
            m.setBillingType(nextType);
        }
        boolean billingTypeChanged = !Objects.equals(prevBillingType, m.getBillingType());
        if (body.has("billingCycle")) {
            String next = body.get("billingCycle").isNull() ? "NONE" : body.get("billingCycle").asText().trim().toUpperCase(Locale.ROOT);
            m.setBillingCycle(next);
        }
        if (body.has("cycleDays")) {
            m.setCycleDays(body.get("cycleDays").isNull() ? null : body.get("cycleDays").asInt());
        }
        if (billingTypeChanged) {
            if ("RECURRING".equals(m.getBillingType())) {
                if (m.getBillingCycle() == null || "NONE".equals(m.getBillingCycle())) {
                    m.setBillingCycle("MONTHLY");
                }
                if (m.getRenewalIntent() == null || "NONE".equals(m.getRenewalIntent())) {
                    m.setRenewalIntent("PLANNED");
                }
                if ("LOST".equals(m.getManualStatus())) {
                    m.setManualStatus(null);
                }
                m.setLongTermUntil(null);
                m.setRemainingBalance(null);
            } else {
                m.setBillingCycle("NONE");
                m.setCycleDays(null);
                m.setRenewalIntent("NONE");
                m.setRemindEnabled(false);
                m.setRemindDays(null);
                if ("ONE_TIME".equals(m.getBillingType()) || "RECHARGE".equals(m.getBillingType())) {
                    m.setLongTermUntil(null);
                    if ("LOST".equals(m.getManualStatus())) {
                        m.setManualStatus(null);
                    }
                }
                if (!"RECHARGE".equals(m.getBillingType())) {
                    m.setRemainingBalance(null);
                }
            }
        }
        if (!"CUSTOM".equals(m.getBillingCycle())) {
            m.setCycleDays(null);
        }
        validateCombinations(m.getBillingType(), m.getBillingCycle(), m.getCycleDays(), m.getRenewalIntent(), m.getManualStatus());

        if (body.has("usePlatform")) m.setUsePlatform(textOrNull(body.get("usePlatform")));
        if (body.has("accountHint")) m.setAccountHint(textOrNull(body.get("accountHint")));
        if (body.has("loginAccount")) m.setLoginAccount(textOrNull(body.get("loginAccount")));
        if (body.has("loginEmail")) m.setLoginEmail(textOrNull(body.get("loginEmail")));
        if (body.has("loginPhone")) m.setLoginPhone(textOrNull(body.get("loginPhone")));
        if (body.has("quickLoginProviders")) {
            List<String> rawList = new ArrayList<>();
            JsonNode arr = body.get("quickLoginProviders");
            if (arr != null && !arr.isNull()) {
                if (!arr.isArray()) {
                    throw new BizException(ErrorCode.VALIDATION_ERROR, "quickLoginProviders 必须为数组");
                }
                for (JsonNode item : arr) {
                    if (item != null && !item.isNull()) rawList.add(item.asText());
                }
            }
            List<String> normalized = normalizeQuickProviders(rawList);
            m.setQuickLoginProviders(serializeQuickProviders(normalized));
            if (!normalized.contains("OTHER")) {
                m.setQuickLoginOther(null);
            }
        }
        if (body.has("quickLoginOther")) {
            List<String> curProviders = parseQuickProviders(m.getQuickLoginProviders());
            m.setQuickLoginOther(curProviders.contains("OTHER") ? textOrNull(body.get("quickLoginOther")) : null);
        }
        if (body.has("seatLimit")) m.setSeatLimit(textOrNull(body.get("seatLimit")));
        if (body.has("icon")) {
            m.setIcon(dictIconHelper.normalizeForStorage(textOrNull(body.get("icon")), "membership"));
        }
        if (body.has("licenseKey")) {
            String raw = textOrNull(body.get("licenseKey"));
            if (raw == null) {
                m.setLicenseKeyEnc(null);
                m.setLicenseKeyLast4(null);
            } else {
                m.setLicenseKeyEnc(cryptoHelper.encrypt(raw));
                m.setLicenseKeyLast4(MembershipCryptoHelper.extractLast4(raw));
            }
        }
        if (body.has("websiteUrl")) m.setWebsiteUrl(SafeUrlValidator.normalizeHttpUrlOrNull(textOrNull(body.get("websiteUrl")), "官网网址"));
        if (body.has("externalNoteUrl")) m.setExternalNoteUrl(SafeUrlValidator.normalizeHttpUrlOrNull(textOrNull(body.get("externalNoteUrl")), "外部笔记链接"));
        if (body.has("description")) m.setDescription(textOrNull(body.get("description")));
        if (body.has("notes")) m.setNotes(body.get("notes").isNull() ? null : body.get("notes").asText());
        if (body.has("currentExpireDate")) {
            if ("RECURRING".equals(m.getBillingType())) {
                LocalDate manualExp = dateOrNull(body.get("currentExpireDate"));
                m.setCurrentExpireDate(manualExp);
                if (manualExp == null) {
                    m.setLegacyExpireDate(null);
                }
            } else {
                m.setCurrentExpireDate(null);
            }
        }
        if (body.has("longTermUntil")) {
            if (!"PERMANENT".equals(m.getBillingType())) {
                m.setLongTermUntil(null);
            } else {
                m.setLongTermUntil(dateOrNull(body.get("longTermUntil")));
            }
        }
        if (body.has("remainingBalance")) {
            if ("RECHARGE".equals(m.getBillingType())) {
                BigDecimal rawBal = decimalOrNull(body.get("remainingBalance"));
                m.setRemainingBalance(rawBal == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : normalizeBalance(rawBal));
            } else {
                m.setRemainingBalance(null);
            }
        } else if (billingTypeChanged && "RECHARGE".equals(m.getBillingType()) && m.getRemainingBalance() == null) {
            List<MembershipRecord> existingRecs = recordMapper.findByMembershipId(id);
            m.setRemainingBalance(sumActiveQuotaCny(existingRecs));
        }
        if (body.has("remindEnabled")) {
            m.setRemindEnabled("RECURRING".equals(m.getBillingType())
                    && !body.get("remindEnabled").isNull() && body.get("remindEnabled").asBoolean());
        }
        if (body.has("remindDays")) {
            Integer days = body.get("remindDays").isNull() ? null : body.get("remindDays").asInt();
            if (days != null && (days < 1 || days > 365)) throw new BizException(ErrorCode.VALIDATION_ERROR, "提醒天数须在 1..365 之间");
            m.setRemindDays("RECURRING".equals(m.getBillingType()) ? days : null);
        }
        if (!"RECURRING".equals(m.getBillingType())) {
            m.setRemindEnabled(false);
            m.setRemindDays(null);
        }
        membershipMapper.update(m);
        if (billingTypeChanged) {
            recomputeDates(m);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public PatchSnapshotDTO updateIntent(Long id, IntentRequest req) {
        DigitalMembership m = membershipMapper.findByIdForUpdate(id);
        if (m == null) throw new BizException(ErrorCode.MEMBERSHIP_NOT_FOUND);
        String next = req.renewalIntent().trim().toUpperCase(Locale.ROOT);
        validateCombinations(m.getBillingType(), m.getBillingCycle(), m.getCycleDays(), next, m.getManualStatus());
        if ("AUTO_RENEW".equals(next) && hasDisabledPeriodRecordInList(recordMapper.findByMembershipId(id))) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "存在未启用的待生效流水，请先启用或删除后再开启自动续费");
        }
        membershipMapper.updateIntent(id, next);
        m.setRenewalIntent(next);
        return snapshot(m);
    }

    @Transactional(rollbackFor = Exception.class)
    public PatchSnapshotDTO updateStatus(Long id, StatusRequest req) {
        DigitalMembership m = membershipMapper.findByIdForUpdate(id);
        if (m == null) throw new BizException(ErrorCode.MEMBERSHIP_NOT_FOUND);
        String next = req.status().trim().toUpperCase(Locale.ROOT);
        String nextManual;
        if ("ACTIVE".equals(next)) {
            nextManual = null;
        } else if ("STOPPED".equals(next) || "LOST".equals(next)) {
            validateCombinations(m.getBillingType(), m.getBillingCycle(), m.getCycleDays(), m.getRenewalIntent(), next);
            nextManual = next;
        } else {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "状态操作仅支持 ACTIVE / STOPPED / LOST");
        }
        membershipMapper.updateManualStatus(id, nextManual);
        m.setManualStatus(nextManual);
        return snapshot(m);
    }

    @Transactional(rollbackFor = Exception.class)
    public PatchSnapshotDTO updateBalance(Long id, BalanceRequest req) {
        DigitalMembership m = membershipMapper.findByIdForUpdate(id);
        if (m == null) throw new BizException(ErrorCode.MEMBERSHIP_NOT_FOUND);
        if (!MembershipBillingType.RECHARGE.name().equals(m.getBillingType())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "仅充值会员支持修改余额");
        }
        BigDecimal nextBal = normalizeBalance(req.remainingBalance());
        membershipMapper.updateRemainingBalance(id, nextBal);
        m.setRemainingBalance(nextBal);

        if (nextBal.compareTo(BigDecimal.ZERO) == 0 && Boolean.TRUE.equals(req.exhaustActiveRecords())) {
            LocalDate today = todayShanghai();
            List<MembershipRecord> recs = recordMapper.findByMembershipId(id);
            for (MembershipRecord r : recs) {
                if (isQuotaRecord(r) && r.getExhaustedDate() == null && r.getPurchaseDate() != null) {
                    LocalDate exDate = today.isBefore(r.getPurchaseDate()) ? r.getPurchaseDate() : today;
                    recordMapper.updateExhaustedDate(r.getId(), exDate);
                }
            }
        }
        return snapshot(m);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        DigitalMembership m = membershipMapper.findByIdForUpdate(id);
        if (m == null) throw new BizException(ErrorCode.MEMBERSHIP_NOT_FOUND);
        List<MembershipRecord> recs = recordMapper.findByMembershipId(id);
        for (MembershipRecord r : recs) {
            attachmentMapper.softDeleteByBiz("MEMBERSHIP_RECORD", r.getId());
        }
        recordMapper.softDeleteByMembershipId(id);
        membershipMapper.softDelete(id);
    }

    // ───────────────────────── 流水写操作 ─────────────────────────

    @Transactional(rollbackFor = Exception.class)
    public Long createRecord(Long membershipId, RecordCreateRequest req) {
        DigitalMembership m = membershipMapper.findByIdForUpdate(membershipId);
        if (m == null) throw new BizException(ErrorCode.MEMBERSHIP_NOT_FOUND);
        if (Boolean.TRUE.equals(req.resumeFromStopped()) && m.getManualStatus() != null) {
            membershipMapper.updateManualStatus(membershipId, null);
            m.setManualStatus(null);
        }
        if (req.updateRenewalIntent() != null && !req.updateRenewalIntent().isBlank()) {
            String ni = req.updateRenewalIntent().trim().toUpperCase(Locale.ROOT);
            validateCombinations(m.getBillingType(), m.getBillingCycle(), m.getCycleDays(), ni, m.getManualStatus());
            if ("AUTO_RENEW".equals(ni)) {
                if (hasDisabledPeriodRecordInList(recordMapper.findByMembershipId(membershipId))) {
                    throw new BizException(ErrorCode.VALIDATION_ERROR, "存在未启用的待生效流水，请先启用或删除后再开启自动续费");
                }
                boolean isRecurring = "RECURRING".equals(m.getBillingType());
                String rt = req.recordType() == null ? "" : req.recordType().trim().toUpperCase(Locale.ROOT);
                boolean isPeriodType = isRecurring && ("INITIAL".equals(rt) || "RENEWAL".equals(rt) || "GIFT".equals(rt)
                        || ("UPGRADE".equals(rt) && Boolean.TRUE.equals(req.extendsPeriod())));
                boolean enabled = !isRecurring || !Boolean.FALSE.equals(req.isEnabled());
                if (isPeriodType && !enabled) {
                    throw new BizException(ErrorCode.VALIDATION_ERROR, "当前已开启自动续费，请先关闭自动续费后再登记未启用流水");
                }
            }
            membershipMapper.updateIntent(membershipId, ni);
            m.setRenewalIntent(ni);
        }
        return insertRecordInternal(m, req, false);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateRecord(Long membershipId, Long recordId, JsonNode body) {
        if (body == null || !body.isObject() || body.isEmpty()) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "请求体不能为空");
        }
        Iterator<String> names = body.fieldNames();
        while (names.hasNext()) {
            String f = names.next();
            if (!ALLOWED_RECORD_UPDATE_FIELDS.contains(f)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "不支持的流水字段：" + f);
            }
        }
        DigitalMembership m = membershipMapper.findByIdForUpdate(membershipId);
        if (m == null) throw new BizException(ErrorCode.MEMBERSHIP_NOT_FOUND);
        MembershipRecord r = recordMapper.findByIdAndMembership(recordId, membershipId);
        if (r == null) throw new BizException(ErrorCode.MEMBERSHIP_RECORD_NOT_FOUND);

        boolean currencyChanged = false;
        String nextCurrency = r.getCurrency();
        BigDecimal nextOrig = r.getOriginalAmount();
        BigDecimal nextRate = r.getExchangeRate();
        BigDecimal nextCny = r.getAmountCny();

        if (body.has("currency")) {
            String c = textOrNull(body.get("currency"));
            if (c != null) {
                c = c.toUpperCase(Locale.ROOT);
                currencyChanged = !Objects.equals(c, r.getCurrency());
                nextCurrency = c;
            }
        }
        if (body.has("originalAmount")) nextOrig = decimalOrNull(body.get("originalAmount"));
        if (body.has("exchangeRate")) nextRate = decimalOrNull(body.get("exchangeRate"));
        else if (currencyChanged && !"CNY".equals(nextCurrency)) nextRate = null;
        if (body.has("amountCny")) nextCny = decimalOrNull(body.get("amountCny"));
        else if (currencyChanged && !"CNY".equals(nextCurrency)) nextCny = null;

        boolean wasActiveQuota = "RECHARGE".equals(m.getBillingType()) && isQuotaRecord(r) && r.getExhaustedDate() == null;
        BigDecimal oldAmountCny = r.getAmountCny();

        NormalizedMoney money = normalizeMoney(nextCurrency, nextOrig, nextRate, nextCny);
        r.setCurrency(money.currency());
        r.setOriginalAmount(money.originalAmount());
        r.setExchangeRate(money.exchangeRate());
        r.setAmountCny(money.amountCny());

        List<MembershipRecord> beforeList = recordMapper.findByMembershipId(membershipId);
        LocalDate curExpBefore = effectiveExpireDate(m, beforeList);
        LocalDate maxAdvancingBefore = maxAdvancingPeriodEnd(beforeList);
        boolean prevEnabled = !Boolean.FALSE.equals(r.getEnabled());

        if (body.has("recordType")) {
            String nextType = body.get("recordType").asText().trim().toUpperCase(Locale.ROOT);
            parseEnum(MembershipRecordType.class, nextType, "recordType");
            r.setRecordType(nextType);
        }
        if (body.has("extendsPeriod")) {
            r.setExtendsPeriod(!body.get("extendsPeriod").isNull() && body.get("extendsPeriod").asBoolean());
        }

        if (body.has("isEnabled")) {
            boolean nextEnabled = !body.get("isEnabled").isNull() && body.get("isEnabled").asBoolean();
            if (prevEnabled && !nextEnabled) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "已启用的流水不支持改回未启用");
            }
            if (!prevEnabled && nextEnabled) {
                LocalDate actDate = body.has("activatedDate") && !body.get("activatedDate").isNull()
                        ? dateOrNull(body.get("activatedDate"))
                        : todayShanghai();
                if (body.has("planName")) r.setPlanName(textOrNull(body.get("planName")));
                if (body.has("platformId")) {
                    Long pid = body.get("platformId").isNull() ? null : body.get("platformId").asLong();
                    applyPlatform(r, pid);
                }
                if (body.has("purchaseDate")) r.setPurchaseDate(dateOrNull(body.get("purchaseDate")));
                if (body.has("exhaustedDate")) r.setExhaustedDate(dateOrNull(body.get("exhaustedDate")));
                if (body.has("orderNo")) r.setOrderNo(textOrNull(body.get("orderNo")));
                if (body.has("purchaseUrl")) r.setPurchaseUrl(SafeUrlValidator.normalizeHttpUrlOrNull(textOrNull(body.get("purchaseUrl")), "购买链接"));
                if (body.has("notes")) r.setNotes(body.get("notes").isNull() ? null : body.get("notes").asText());
                if (r.getExhaustedDate() != null) {
                    validateExhaustDate(r.getPurchaseDate(), r.getExhaustedDate());
                }
                if ("RECURRING".equals(m.getBillingType()) && isPeriodTypeRecord(r)) {
                    applyActivation(m, r, actDate,
                            body.has("periodDays") && !body.get("periodDays").isNull() ? body.get("periodDays").asInt() : r.getPeriodDays(),
                            body.has("billingCycleSnapshot") ? textOrNull(body.get("billingCycleSnapshot")) : r.getBillingCycleSnapshot(),
                            body.has("periodEnd") ? dateOrNull(body.get("periodEnd")) : null);
                } else {
                    r.setEnabled(true);
                    r.setActivatedDate(actDate);
                }
                recordMapper.update(r);
                recomputeFirstPurchaseDateOnly(m);
                return;
            }
        }

        if (body.has("planName")) r.setPlanName(textOrNull(body.get("planName")));
        if (body.has("platformId")) {
            Long pid = body.get("platformId").isNull() ? null : body.get("platformId").asLong();
            applyPlatform(r, pid);
        }
        if (body.has("purchaseDate")) r.setPurchaseDate(dateOrNull(body.get("purchaseDate")));
        if (body.has("activatedDate")) r.setActivatedDate(dateOrNull(body.get("activatedDate")));
        if (body.has("billingCycleSnapshot")) r.setBillingCycleSnapshot(textOrNull(body.get("billingCycleSnapshot")));
        if (body.has("periodStart")) r.setPeriodStart(dateOrNull(body.get("periodStart")));
        if (body.has("periodEnd")) r.setPeriodEnd(dateOrNull(body.get("periodEnd")));
        if (body.has("exhaustedDate")) r.setExhaustedDate(dateOrNull(body.get("exhaustedDate")));
        if (body.has("orderNo")) r.setOrderNo(textOrNull(body.get("orderNo")));
        if (body.has("purchaseUrl")) r.setPurchaseUrl(SafeUrlValidator.normalizeHttpUrlOrNull(textOrNull(body.get("purchaseUrl")), "购买链接"));
        if (body.has("notes")) r.setNotes(body.get("notes").isNull() ? null : body.get("notes").asText());

        if (r.getPeriodStart() != null && r.getPeriodEnd() != null && r.getPeriodEnd().isBefore(r.getPeriodStart())) {
            throw new BizException(ErrorCode.DATE_RANGE_CONFLICT, "结束日期不能早于开始日期");
        }
        // 允许提前续费/重叠周期区间
        if (prevEnabled) {
            r.setPeriodDays(computePeriodDays(r.getPeriodStart(), r.getPeriodEnd()));
        } else if (body.has("periodDays") && !body.get("periodDays").isNull()) {
            r.setPeriodDays(Math.max(1, body.get("periodDays").asInt()));
        }
        if (r.getExhaustedDate() != null) {
            validateExhaustDate(r.getPurchaseDate(), r.getExhaustedDate());
        }
        recordMapper.update(r);

        if ("RECHARGE".equals(m.getBillingType())) {
            boolean nowActiveQuota = isQuotaRecord(r) && r.getExhaustedDate() == null;
            BigDecimal oldContrib = (wasActiveQuota && oldAmountCny != null) ? oldAmountCny : BigDecimal.ZERO;
            BigDecimal newContrib = (nowActiveQuota && r.getAmountCny() != null) ? r.getAmountCny() : BigDecimal.ZERO;
            BigDecimal delta = newContrib.subtract(oldContrib);
            if (delta.compareTo(BigDecimal.ZERO) != 0) {
                List<MembershipRecord> afterList = recordMapper.findByMembershipId(membershipId);
                BigDecimal curBal = m.getRemainingBalance() != null ? m.getRemainingBalance() : BigDecimal.ZERO;
                BigDecimal nextBal = hasAnyActiveQuota(afterList)
                        ? clampBalanceNonNegative(curBal.add(delta))
                        : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                m.setRemainingBalance(nextBal);
                membershipMapper.updateRemainingBalance(membershipId, nextBal);
            }
        }

        if ("RECURRING".equals(m.getBillingType())) {
            List<MembershipRecord> afterList = recordMapper.findByMembershipId(membershipId);
            LocalDate maxAdvancingAfter = maxAdvancingPeriodEnd(afterList);
            syncCurrentExpireDateAfterMutation(m, curExpBefore, maxAdvancingBefore, maxAdvancingAfter);
        }
        recomputeFirstPurchaseDateOnly(m);
    }

    @Transactional(rollbackFor = Exception.class)
    public PatchSnapshotDTO activateRecord(Long membershipId, Long recordId, ActivateRecordRequest req) {
        DigitalMembership m = membershipMapper.findByIdForUpdate(membershipId);
        if (m == null) throw new BizException(ErrorCode.MEMBERSHIP_NOT_FOUND);
        if (!"RECURRING".equals(m.getBillingType())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "仅周期会员流水支持手动启用");
        }
        MembershipRecord r = recordMapper.findByIdAndMembership(recordId, membershipId);
        if (r == null) throw new BizException(ErrorCode.MEMBERSHIP_RECORD_NOT_FOUND);
        if (!Boolean.FALSE.equals(r.getEnabled())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "该流水已启用");
        }
        LocalDate actDate = req.activatedDate() != null ? req.activatedDate() : todayShanghai();
        applyActivation(m, r, actDate, req.periodDays(), req.billingCycleSnapshot(), req.periodEnd());
        recordMapper.update(r);
        recomputeFirstPurchaseDateOnly(m);
        return snapshot(m);
    }

    private void applyActivation(DigitalMembership m, MembershipRecord r, LocalDate actDate,
                                 Integer requestedDays, String requestedCycle, LocalDate requestedEnd) {
        List<MembershipRecord> existing = recordMapper.findByMembershipId(m.getId());
        LocalDate curExp = effectiveExpireDate(m, existing);
        String cycleSnap = (requestedCycle != null && !requestedCycle.isBlank())
                ? requestedCycle.trim().toUpperCase(Locale.ROOT)
                : (r.getBillingCycleSnapshot() != null ? r.getBillingCycleSnapshot() : m.getBillingCycle());
        Integer durationDays = requestedDays != null && requestedDays > 0 ? requestedDays
                : (r.getPeriodDays() != null && r.getPeriodDays() > 0 ? r.getPeriodDays() : defaultDaysForCycle(cycleSnap, m.getCycleDays()));
        LocalDate baseStart = computeActivationBaseStart(curExp, actDate);
        LocalDate periodEnd = requestedEnd != null ? requestedEnd : addRecordDuration(baseStart, cycleSnap, durationDays);
        if (periodEnd.isBefore(baseStart)) {
            throw new BizException(ErrorCode.DATE_RANGE_CONFLICT, "结束日期不能早于开始日期");
        }
        r.setEnabled(true);
        r.setActivatedDate(actDate);
        r.setBillingCycleSnapshot(cycleSnap);
        r.setPeriodStart(baseStart);
        r.setPeriodEnd(periodEnd);
        r.setPeriodDays(computePeriodDays(baseStart, periodEnd));
        m.setCurrentExpireDate(periodEnd);
    }

    private boolean hasDisabledPeriodRecordInList(List<MembershipRecord> recs) {
        if (recs == null) return false;
        for (MembershipRecord r : recs) {
            if (Boolean.FALSE.equals(r.getEnabled()) && isPeriodTypeRecord(r)) {
                return true;
            }
        }
        return false;
    }

    @Transactional(rollbackFor = Exception.class)
    public PatchSnapshotDTO exhaustRecord(Long membershipId, Long recordId, JsonNode body) {
        if (body == null || !body.has("exhaustedDate")) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "必须显式传入 exhaustedDate 字段（传 null 表示撤销）");
        }
        DigitalMembership m = membershipMapper.findByIdForUpdate(membershipId);
        if (m == null) throw new BizException(ErrorCode.MEMBERSHIP_NOT_FOUND);
        if (!MembershipBillingType.RECHARGE.name().equals(m.getBillingType())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "仅充值会员支持标记用完日期");
        }
        MembershipRecord r = recordMapper.findByIdAndMembership(recordId, membershipId);
        if (r == null) throw new BizException(ErrorCode.MEMBERSHIP_RECORD_NOT_FOUND);
        if (!isQuotaRecord(r)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "仅首次充值或充值额度记录可标记用完");
        }
        boolean wasExhausted = r.getExhaustedDate() != null;
        LocalDate exDate = dateOrNull(body.get("exhaustedDate"));
        if (exDate != null) {
            validateExhaustDate(r.getPurchaseDate(), exDate);
        }
        recordMapper.updateExhaustedDate(recordId, exDate);

        BigDecimal explicitBalance = (body.has("remainingBalance") && !body.get("remainingBalance").isNull())
                ? normalizeBalance(decimalOrNull(body.get("remainingBalance")))
                : null;
        if (explicitBalance != null) {
            m.setRemainingBalance(explicitBalance);
            membershipMapper.updateRemainingBalance(membershipId, explicitBalance);
        } else {
            BigDecimal curBal = m.getRemainingBalance() != null ? m.getRemainingBalance() : BigDecimal.ZERO;
            BigDecimal amt = r.getAmountCny() != null ? r.getAmountCny() : BigDecimal.ZERO;
            if (exDate != null && !wasExhausted) {
                List<MembershipRecord> afterList = recordMapper.findByMembershipId(membershipId);
                BigDecimal nextBal = !hasAnyActiveQuota(afterList)
                        ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                        : clampBalanceNonNegative(curBal.subtract(amt));
                m.setRemainingBalance(nextBal);
                membershipMapper.updateRemainingBalance(membershipId, nextBal);
            } else if (exDate == null && wasExhausted) {
                BigDecimal nextBal = clampBalanceNonNegative(curBal.add(amt));
                m.setRemainingBalance(nextBal);
                membershipMapper.updateRemainingBalance(membershipId, nextBal);
            }
        }
        return snapshot(m);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteRecord(Long membershipId, Long recordId) {
        DigitalMembership m = membershipMapper.findByIdForUpdate(membershipId);
        if (m == null) throw new BizException(ErrorCode.MEMBERSHIP_NOT_FOUND);
        MembershipRecord r = recordMapper.findByIdAndMembership(recordId, membershipId);
        if (r == null) throw new BizException(ErrorCode.MEMBERSHIP_RECORD_NOT_FOUND);
        boolean wasAdvancing = "RECURRING".equals(m.getBillingType()) && isPeriodAdvancingRecord(r);
        boolean wasActiveRechargeQuota = "RECHARGE".equals(m.getBillingType()) && isQuotaRecord(r) && r.getExhaustedDate() == null;
        List<MembershipRecord> beforeList = recordMapper.findByMembershipId(membershipId);
        LocalDate curExpBefore = effectiveExpireDate(m, beforeList);
        LocalDate maxAdvancingBefore = maxAdvancingPeriodEnd(beforeList);
        attachmentMapper.softDeleteByBiz("MEMBERSHIP_RECORD", recordId);
        recordMapper.softDelete(recordId);
        if (wasAdvancing) {
            List<MembershipRecord> afterList = recordMapper.findByMembershipId(membershipId);
            LocalDate maxAdvancingAfter = maxAdvancingPeriodEnd(afterList);
            syncCurrentExpireDateAfterMutation(m, curExpBefore, maxAdvancingBefore, maxAdvancingAfter);
        }
        if (wasActiveRechargeQuota) {
            List<MembershipRecord> afterList = recordMapper.findByMembershipId(membershipId);
            BigDecimal curBal = m.getRemainingBalance() != null ? m.getRemainingBalance() : BigDecimal.ZERO;
            BigDecimal amt = r.getAmountCny() != null ? r.getAmountCny() : BigDecimal.ZERO;
            BigDecimal nextBal = !hasAnyActiveQuota(afterList)
                    ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                    : clampBalanceNonNegative(curBal.subtract(amt));
            m.setRemainingBalance(nextBal);
            membershipMapper.updateRemainingBalance(membershipId, nextBal);
        }
        recomputeFirstPurchaseDateOnly(m);
    }

    private LocalDate maxAdvancingPeriodEnd(List<MembershipRecord> recs) {
        LocalDate max = null;
        if (recs != null) {
            for (MembershipRecord r : recs) {
                if (isPeriodAdvancingRecord(r) && (max == null || r.getPeriodEnd().isAfter(max))) {
                    max = r.getPeriodEnd();
                }
            }
        }
        return max;
    }

    /**
     * 流水编辑或删除后同步主档持久化 current_expire_date：
     * - 仅当最晚有效周期记录的结束日发生变化时才调整，删改早期/补录旧记录不误扣当前有效期；
     * - 若此前存在正向手动补偿天数（curExpBefore > maxBefore），自动将补偿迁移到新的 maxAfter 上；
     * - 持久化契约：本方法更新实体字段后，由调用方统一执行 {@link #recomputeFirstPurchaseDateOnly(DigitalMembership)}
     *   将 first_purchase_date 与 current_expire_date 写入库；仅在清空最后一条周期流水需同步清除 legacy_expire_date 时在此调用 update。
     */
    private void syncCurrentExpireDateAfterMutation(DigitalMembership m, LocalDate curExpBefore,
                                                    LocalDate maxBefore, LocalDate maxAfter) {
        if (maxAfter == null) {
            if (maxBefore != null) {
                m.setCurrentExpireDate(null);
                m.setLegacyExpireDate(null);
                membershipMapper.update(m);
            }
            return;
        }
        if (maxBefore == null) {
            if (curExpBefore == null || maxAfter.isAfter(curExpBefore)) {
                m.setCurrentExpireDate(maxAfter);
            }
            return;
        }
        if (maxAfter.equals(maxBefore)) {
            return;
        }
        long manualOffset = curExpBefore != null ? ChronoUnit.DAYS.between(maxBefore, curExpBefore) : 0L;
        m.setCurrentExpireDate(manualOffset > 0 ? maxAfter.plusDays(manualOffset) : maxAfter);
    }

    // ───────────────────────── 独立汇总统计 ─────────────────────────

    public SummaryDTO summary(LocalDate dateFrom, LocalDate dateTo, Long categoryId, String billingType, String granularity) {
        return summary(dateFrom, dateTo, categoryId, billingType, granularity, null);
    }

    public SummaryDTO summary(LocalDate dateFrom, LocalDate dateTo, Long categoryId, String billingType,
                              String granularity, Integer analysisYear) {
        String gran = (granularity == null || granularity.isBlank()) ? "month" : granularity.trim().toLowerCase(Locale.ROOT);
        if (!Set.of("month", "year").contains(gran)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "granularity 仅支持 month 或 year");
        }
        LocalDate today = todayShanghai();
        int defaultRemindDays = settingsService.getDefaultRemindDays();
        Map<Long, DictMembershipCategory> catMap = categoryMap();

        List<DigitalMembership> memberships = membershipMapper.findAllActive().stream()
                .filter(m -> categoryId == null || (categoryId == 0L ? m.getCategoryId() == null : Objects.equals(m.getCategoryId(), categoryId)))
                .filter(m -> billingType == null || billingType.isBlank() || billingType.equals(m.getBillingType()))
                .toList();
        Map<Long, List<MembershipRecord>> recordsMap = groupRecords(memberships);

        BigDecimal totalSpend = BigDecimal.ZERO;
        BigDecimal undatedSpend = BigDecimal.ZERO;
        int undatedCount = 0;
        int activeCount = 0, expiredCount = 0, exhaustedCount = 0, stoppedCount = 0, lostCount = 0;
        int missingAmountCount = 0, pendingFxCount = 0, noRecordCount = 0;
        int noticeCount = 0, within30Count = 0, within90Count = 0;
        BigDecimal estMonthly = BigDecimal.ZERO;
        int activePricedRecurring = 0;

        Map<String, BigDecimal> typeSpend = new LinkedHashMap<>();
        Map<String, Integer> typeCount = new LinkedHashMap<>();
        for (String bt : List.of("PERMANENT", "RECURRING", "ONE_TIME", "RECHARGE")) {
            typeSpend.put(bt, BigDecimal.ZERO);
            typeCount.put(bt, 0);
        }

        Map<Long, BigDecimal> catSpend = new HashMap<>();
        Map<Long, Integer> catCount = new HashMap<>();
        BigDecimal uncatSpend = BigDecimal.ZERO;
        int uncatCount = 0;

        Map<String, BigDecimal> bucketSpend = new TreeMap<>();
        Map<String, Integer> bucketCount = new TreeMap<>();

        boolean hasDateFilter = dateFrom != null || dateTo != null;

        for (DigitalMembership m : memberships) {
            List<MembershipRecord> recs = recordsMap.getOrDefault(m.getId(), List.of());
            String st = deriveStatus(m, recs, today);
            switch (st) {
                case "ACTIVE" -> activeCount++;
                case "EXPIRED" -> expiredCount++;
                case "EXHAUSTED" -> exhaustedCount++;
                case "STOPPED" -> stoppedCount++;
                case "LOST" -> lostCount++;
            }
            if (recs.isEmpty()) noRecordCount++;
            typeCount.merge(m.getBillingType(), 1, Integer::sum);

            if (m.getCategoryId() == null) uncatCount++;
            else catCount.merge(m.getCategoryId(), 1, Integer::sum);

            LocalDate expire = effectiveExpireDate(m, recs);
            if (isRemindEligible(m, expire)) {
                long days = ChronoUnit.DAYS.between(today, expire);
                int effDays = m.getRemindDays() != null ? m.getRemindDays() : defaultRemindDays;
                if (days <= effDays) noticeCount++;
                if (days >= 0 && days <= 30) within30Count++;
                if (days >= 0 && days <= 90) within90Count++;
            }

            if (MembershipBillingType.RECURRING.name().equals(m.getBillingType())
                    && m.getManualStatus() == null
                    && MembershipStatus.ACTIVE.name().equals(st)
                    && (MembershipRenewalIntent.AUTO_RENEW.name().equals(m.getRenewalIntent())
                        || MembershipRenewalIntent.PLANNED.name().equals(m.getRenewalIntent()))) {
                Optional<BigDecimal> mVal = recs.stream()
                        .filter(r -> ("INITIAL".equals(r.getRecordType()) || "RENEWAL".equals(r.getRecordType()))
                                && r.getAmountCny() != null && r.getAmountCny().compareTo(BigDecimal.ZERO) > 0)
                        .sorted(Comparator
                                .comparing(MembershipRecord::getPurchaseDate, Comparator.nullsLast(Comparator.reverseOrder()))
                                .thenComparing(MembershipRecord::getPeriodEnd, Comparator.nullsLast(Comparator.reverseOrder()))
                                .thenComparing(MembershipRecord::getId, Comparator.reverseOrder()))
                        .findFirst()
                        .map(MembershipDomainSupport::toMonthlyRecurring);
                if (mVal.isPresent()) {
                    estMonthly = estMonthly.add(mVal.get());
                    activePricedRecurring++;
                }
            }

            for (MembershipRecord r : recs) {
                if (r.getPurchaseDate() == null && r.getAmountCny() != null) {
                    undatedSpend = undatedSpend.add(r.getAmountCny());
                    undatedCount++;
                }
                boolean inDate = !hasDateFilter || (r.getPurchaseDate() != null
                        && (dateFrom == null || !r.getPurchaseDate().isBefore(dateFrom))
                        && (dateTo == null || !r.getPurchaseDate().isAfter(dateTo)));
                if (!inDate) continue;

                if (r.getOriginalAmount() == null) missingAmountCount++;
                else if (!"CNY".equals(r.getCurrency()) && r.getAmountCny() == null) pendingFxCount++;

                if (r.getAmountCny() != null) {
                    totalSpend = totalSpend.add(r.getAmountCny());
                    typeSpend.merge(m.getBillingType(), r.getAmountCny(), BigDecimal::add);
                    if (m.getCategoryId() == null) uncatSpend = uncatSpend.add(r.getAmountCny());
                    else catSpend.merge(m.getCategoryId(), r.getAmountCny(), BigDecimal::add);

                    if (r.getPurchaseDate() != null) {
                        String key = "year".equals(gran)
                                ? String.valueOf(r.getPurchaseDate().getYear())
                                : YearMonth.from(r.getPurchaseDate()).toString();
                        bucketSpend.merge(key, r.getAmountCny(), BigDecimal::add);
                        bucketCount.merge(key, 1, Integer::sum);
                    }
                }
            }
        }

        List<BillingTypeSummaryDTO> byType = List.of("PERMANENT", "RECURRING", "ONE_TIME", "RECHARGE").stream()
                .map(bt -> new BillingTypeSummaryDTO(bt, typeCount.getOrDefault(bt, 0), scale2(typeSpend.getOrDefault(bt, BigDecimal.ZERO))))
                .toList();

        List<CategorySummaryDTO> byCat = new ArrayList<>();
        for (Map.Entry<Long, Integer> e : catCount.entrySet()) {
            DictMembershipCategory c = catMap.get(e.getKey());
            byCat.add(new CategorySummaryDTO(
                    e.getKey(),
                    c == null ? "unknown" : c.getCode(),
                    c == null ? "未知分类" : c.getName(),
                    c == null ? "#6B7280" : c.getColor(),
                    e.getValue(),
                    scale2(catSpend.getOrDefault(e.getKey(), BigDecimal.ZERO))
            ));
        }
        if (uncatCount > 0) {
            byCat.add(new CategorySummaryDTO(null, "uncategorized", "未分类", "#6B7280", uncatCount, scale2(uncatSpend)));
        }
        byCat.sort(Comparator.comparing(CategorySummaryDTO::totalSpendCny).reversed());

        List<TrendBucketDTO> trend = buildContinuousTrend(bucketSpend, bucketCount, gran, dateFrom, dateTo, today);
        BigDecimal estMonthlyRounded = scale2(estMonthly);
        BigDecimal estYearlyRounded = scale2(estMonthly.multiply(BigDecimal.valueOf(12)));
        AnnualAnalysisDTO annualAnalysis = buildAnnualAnalysis(memberships, recordsMap, today, analysisYear);

        return new SummaryDTO(today, scale2(totalSpend), scale2(undatedSpend), undatedCount,
                memberships.size(), activeCount, expiredCount, exhaustedCount, stoppedCount, lostCount,
                missingAmountCount, pendingFxCount, noRecordCount,
                estMonthlyRounded, estYearlyRounded, activePricedRecurring,
                noticeCount, within30Count, within90Count, byType, byCat, trend, annualAnalysis);
    }

    private AnnualAnalysisDTO buildAnnualAnalysis(List<DigitalMembership> memberships,
                                                  Map<Long, List<MembershipRecord>> recordsMap,
                                                  LocalDate today,
                                                  Integer requestedYear) {
        int targetYear = (requestedYear != null && requestedYear >= 2000 && requestedYear <= 2100)
                ? requestedYear : today.getYear();
        int prevYear = targetYear - 1;

        TreeSet<Integer> years = new TreeSet<>(Comparator.reverseOrder());
        years.add(today.getYear());
        years.add(targetYear);

        BigDecimal yearTotal = BigDecimal.ZERO;
        BigDecimal prevTotal = BigDecimal.ZERO;
        BigDecimal renewalSpend = BigDecimal.ZERO;
        BigDecimal initialSpend = BigDecimal.ZERO;
        int yearRecordCount = 0;
        Set<Long> paidMembershipIds = new HashSet<>();
        Set<Long> newMembershipIds = new HashSet<>();
        Map<Long, BigDecimal> spendByMember = new HashMap<>();
        Map<Long, Integer> countByMember = new HashMap<>();
        Map<Long, DigitalMembership> memberById = new HashMap<>();

        for (DigitalMembership m : memberships) {
            memberById.put(m.getId(), m);
            List<MembershipRecord> recs = recordsMap.getOrDefault(m.getId(), List.of());
            LocalDate firstDate = effectiveFirstPurchaseDate(m, recs);
            if (firstDate != null && firstDate.getYear() == targetYear) {
                newMembershipIds.add(m.getId());
            }
            for (MembershipRecord r : recs) {
                if (r.getPurchaseDate() == null) continue;
                int y = r.getPurchaseDate().getYear();
                years.add(y);
                BigDecimal amt = r.getAmountCny();
                if (amt == null) continue;
                if (y == targetYear) {
                    yearTotal = yearTotal.add(amt);
                    yearRecordCount++;
                    paidMembershipIds.add(m.getId());
                    spendByMember.merge(m.getId(), amt, BigDecimal::add);
                    countByMember.merge(m.getId(), 1, Integer::sum);
                    if ("RENEWAL".equals(r.getRecordType()) || "TOPUP".equals(r.getRecordType())) {
                        renewalSpend = renewalSpend.add(amt);
                    } else {
                        initialSpend = initialSpend.add(amt);
                    }
                } else if (y == prevYear) {
                    prevTotal = prevTotal.add(amt);
                }
            }
        }

        BigDecimal yoyRate = null;
        if (prevTotal.compareTo(BigDecimal.ZERO) > 0) {
            yoyRate = yearTotal.subtract(prevTotal)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(prevTotal, 1, RoundingMode.HALF_UP);
        }
        BigDecimal renewalShare = yearTotal.compareTo(BigDecimal.ZERO) > 0
                ? renewalSpend.multiply(BigDecimal.valueOf(100)).divide(yearTotal, 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        int monthsElapsed = targetYear == today.getYear()
                ? Math.max(1, today.getMonthValue())
                : (targetYear > today.getYear() ? 1 : 12);
        BigDecimal avgMonthly = yearTotal.divide(BigDecimal.valueOf(monthsElapsed), 2, RoundingMode.HALF_UP);

        List<AnnualTopMembershipDTO> topMemberships = spendByMember.entrySet().stream()
                .filter(e -> e.getValue().compareTo(BigDecimal.ZERO) > 0)
                .sorted(Map.Entry.<Long, BigDecimal>comparingByValue().reversed()
                        .thenComparing(Map.Entry::getKey))
                .limit(3)
                .map(e -> {
                    DigitalMembership m = memberById.get(e.getKey());
                    return new AnnualTopMembershipDTO(
                            m.getId(),
                            m.getName(),
                            m.getIcon(),
                            DictIconHelper.toDisplayValue(m.getIcon(), storagePathHelper),
                            m.getBillingType(),
                            countByMember.getOrDefault(m.getId(), 0),
                            scale2(e.getValue())
                    );
                })
                .toList();

        return new AnnualAnalysisDTO(
                targetYear,
                new ArrayList<>(years),
                scale2(yearTotal),
                scale2(prevTotal),
                yoyRate,
                yearRecordCount,
                paidMembershipIds.size(),
                newMembershipIds.size(),
                scale2(renewalSpend),
                scale2(initialSpend),
                renewalShare,
                avgMonthly,
                topMemberships
        );
    }

    // ───────────────────────── 脱敏导出 ─────────────────────────

    public DataExportDTO export(String format, String scope, Long categoryId, String billingType, String status) {
        String fmt = (format == null || format.isBlank()) ? "json" : format.trim().toLowerCase(Locale.ROOT);
        if (!Set.of("json", "csv").contains(fmt)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "format 仅支持 json 或 csv");
        }
        String sc = (scope == null || scope.isBlank()) ? "memberships" : scope.trim().toLowerCase(Locale.ROOT);
        if (!Set.of("memberships", "records").contains(sc)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "scope 仅支持 memberships 或 records");
        }
        LocalDate today = todayShanghai();
        List<ListItemDTO> items = queryFilteredSorted(null, categoryId, billingType, status, null, null, null, null, null, false, true, "updatedAt", "desc");
        String filename = "digiledger-memberships-" + today + "." + fmt;

        if ("memberships".equals(sc)) {
            if ("json".equals(fmt)) {
                List<Map<String, Object>> rows = items.stream().map(this::exportMembershipRow).toList();
                return new DataExportDTO("json", filename, "application/json", rows);
            }
            StringBuilder csv = new StringBuilder("\uFEFFid,name,categoryName,billingType,billingCycle,status,renewalIntent,usePlatform,seatLimit,firstPurchaseDate,currentExpireDate,longTermUntil,remainingBalance,totalSpendCny,recordCount,updatedAt\r\n");
            for (ListItemDTO m : items) {
                csv.append(m.id()).append(',')
                        .append(csvSafeText(m.name())).append(',')
                        .append(csvSafeText(m.categoryName())).append(',')
                        .append(csvSafeText(m.billingType())).append(',')
                        .append(csvSafeText(m.billingCycle())).append(',')
                        .append(csvSafeText(m.status())).append(',')
                        .append(csvSafeText(m.renewalIntent())).append(',')
                        .append(csvSafeText(m.usePlatform())).append(',')
                        .append(csvSafeText(m.seatLimit())).append(',')
                        .append(csvVal(m.firstPurchaseDate())).append(',')
                        .append(csvVal(m.currentExpireDate())).append(',')
                        .append(csvVal(m.longTermUntil())).append(',')
                        .append(csvVal(m.remainingBalance())).append(',')
                        .append(csvVal(m.totalSpendCny())).append(',')
                        .append(m.recordCount()).append(',')
                        .append(csvVal(m.updatedAt())).append("\r\n");
            }
            return new DataExportDTO("csv", filename, "text/csv;charset=UTF-8", csv.toString());
        }

        List<Long> ids = items.stream().map(ListItemDTO::id).toList();
        Map<Long, String> nameMap = items.stream().collect(Collectors.toMap(ListItemDTO::id, ListItemDTO::name));
        List<MembershipRecord> recs = ids.isEmpty() ? List.of() : recordMapper.findByMembershipIds(ids);
        if ("json".equals(fmt)) {
            List<Map<String, Object>> rows = recs.stream().map(r -> exportRecordRow(r, nameMap.get(r.getMembershipId()))).toList();
            return new DataExportDTO("json", filename, "application/json", rows);
        }
        StringBuilder csv = new StringBuilder("\uFEFFid,membershipId,membershipName,recordType,planName,platformName,purchaseDate,periodStart,periodEnd,exhaustedDate,originalAmount,currency,exchangeRate,amountCny,orderNo\r\n");
        for (MembershipRecord r : recs) {
            csv.append(r.getId()).append(',')
                    .append(r.getMembershipId()).append(',')
                    .append(csvSafeText(nameMap.get(r.getMembershipId()))).append(',')
                    .append(csvSafeText(r.getRecordType())).append(',')
                    .append(csvSafeText(r.getPlanName())).append(',')
                    .append(csvSafeText(r.getPlatformName())).append(',')
                    .append(csvVal(r.getPurchaseDate())).append(',')
                    .append(csvVal(r.getPeriodStart())).append(',')
                    .append(csvVal(r.getPeriodEnd())).append(',')
                    .append(csvVal(r.getExhaustedDate())).append(',')
                    .append(csvVal(r.getOriginalAmount())).append(',')
                    .append(csvSafeText(r.getCurrency())).append(',')
                    .append(csvVal(r.getExchangeRate())).append(',')
                    .append(csvVal(r.getAmountCny())).append(',')
                    .append(csvSafeText(r.getOrderNo())).append("\r\n");
        }
        return new DataExportDTO("csv", filename, "text/csv;charset=UTF-8", csv.toString());
    }

    // ───────────────────────── 受控幂等导入 ─────────────────────────

    @Transactional(rollbackFor = Exception.class)
    public ImportResponseDTO importBatch(ImportRequest req) {
        if (!importEnabled) {
            throw new BizException(ErrorCode.MEMBERSHIP_IMPORT_DISABLED);
        }
        List<ImportItem> items = req.items() == null ? List.of() : req.items();
        List<ImportItem> primaries = items.stream().filter(i -> "PRIMARY".equalsIgnoreCase(i.resolution())).toList();
        List<ImportItem> merged = items.stream().filter(i -> "MERGED".equalsIgnoreCase(i.resolution())).toList();

        List<ImportItemResultDTO> results = new ArrayList<>();
        int created = 0, unchanged = 0, conflict = 0, skippedDeleted = 0;

        for (ImportItem item : primaries) {
            ImportItemResultDTO res = processPrimaryImport(req.sourceSystem(), req.sourceScope(), req.dryRun(), item);
            results.add(res);
            switch (res.outcome()) {
                case "created" -> created++;
                case "unchanged" -> unchanged++;
                case "conflict" -> conflict++;
                case "skippedDeleted" -> skippedDeleted++;
            }
        }
        for (ImportItem item : merged) {
            ImportItemResultDTO res = processMergedImport(req.sourceSystem(), req.sourceScope(), req.dryRun(), item);
            results.add(res);
            switch (res.outcome()) {
                case "created" -> created++;
                case "unchanged" -> unchanged++;
                case "conflict" -> conflict++;
                case "skippedDeleted" -> skippedDeleted++;
            }
        }
        return new ImportResponseDTO(req.dryRun(), items.size(), created, unchanged, conflict, skippedDeleted, results);
    }

    private ImportItemResultDTO processPrimaryImport(String system, String scope, boolean dryRun, ImportItem item) {
        MembershipImportSource existing = importSourceMapper.findByKey(system, scope, item.sourceRecordId());
        if (existing != null) {
            DigitalMembership target = membershipMapper.findByIdIncludeDeleted(existing.getMembershipId());
            if (target != null && Boolean.TRUE.equals(target.getDeleted())) {
                return new ImportItemResultDTO(item.sourceRecordId(), "PRIMARY", "skippedDeleted", target.getId(), existing.getRecordId(), "目标主档已逻辑删除，跳过不复活");
            }
            if (Objects.equals(existing.getSourcePayloadHash(), item.sourcePayloadHash())) {
                return new ImportItemResultDTO(item.sourceRecordId(), "PRIMARY", "unchanged", existing.getMembershipId(), existing.getRecordId(), "已存在且摘要一致");
            }
            return new ImportItemResultDTO(item.sourceRecordId(), "PRIMARY", "conflict", existing.getMembershipId(), existing.getRecordId(), "来源内容已变更，默认不覆盖人工数据");
        }
        if (item.membership() == null) {
            return new ImportItemResultDTO(item.sourceRecordId(), "PRIMARY", "conflict", null, null, "缺少 membership 数据");
        }
        if (dryRun) {
            return new ImportItemResultDTO(item.sourceRecordId(), "PRIMARY", "created", null, null, "dry-run 预检将新建");
        }
        MembershipCreateRequest mReq = item.membership();
        Long newId = create(new MembershipCreateRequest(
                null, mReq.name(), mReq.categoryId(), mReq.billingType(), mReq.billingCycle(),
                mReq.cycleDays(), mReq.renewalIntent(), mReq.manualStatus(), mReq.usePlatform(),
                mReq.accountHint(), mReq.loginAccount(), mReq.loginEmail(), mReq.loginPhone(),
                mReq.quickLoginProviders(), mReq.quickLoginOther(), mReq.seatLimit(), mReq.icon(), mReq.licenseKey(),
                mReq.websiteUrl(), mReq.externalNoteUrl(), mReq.description(), mReq.notes(),
                mReq.legacyFirstPurchaseDate(), mReq.legacyExpireDate(), mReq.longTermUntil(), mReq.remainingBalance(),
                mReq.remindEnabled(), mReq.remindDays(), null
        ));
        Long recId = null;
        if (item.initialRecord() != null) {
            DigitalMembership createdEntity = membershipMapper.findByIdForUpdate(newId);
            recId = insertRecordInternal(createdEntity, item.initialRecord(), true);
        }
        MembershipImportSource src = new MembershipImportSource();
        src.setSourceSystem(system);
        src.setSourceScope(scope);
        src.setSourceRecordId(item.sourceRecordId());
        src.setSourcePayloadHash(item.sourcePayloadHash());
        src.setMembershipId(newId);
        src.setRecordId(recId);
        src.setResolution("PRIMARY");
        importSourceMapper.insert(src);
        return new ImportItemResultDTO(item.sourceRecordId(), "PRIMARY", "created", newId, recId, "已导入");
    }

    private ImportItemResultDTO processMergedImport(String system, String scope, boolean dryRun, ImportItem item) {
        MembershipImportSource existing = importSourceMapper.findByKey(system, scope, item.sourceRecordId());
        if (existing != null) {
            return new ImportItemResultDTO(item.sourceRecordId(), "MERGED",
                    Objects.equals(existing.getSourcePayloadHash(), item.sourcePayloadHash()) ? "unchanged" : "conflict",
                    existing.getMembershipId(), existing.getRecordId(), "合并来源已存在");
        }
        if (item.targetSourceSystem() == null || item.targetSourceScope() == null || item.targetSourceRecordId() == null) {
            return new ImportItemResultDTO(item.sourceRecordId(), "MERGED", "conflict", null, null, "MERGED 缺少完整目标源键");
        }
        MembershipImportSource targetSrc = importSourceMapper.findByKey(
                item.targetSourceSystem(), item.targetSourceScope(), item.targetSourceRecordId());
        if (targetSrc == null) {
            return new ImportItemResultDTO(item.sourceRecordId(), "MERGED", "conflict", null, null, "未找到 MERGED 目标主档来源");
        }
        DigitalMembership target = membershipMapper.findByIdIncludeDeleted(targetSrc.getMembershipId());
        if (target == null || Boolean.TRUE.equals(target.getDeleted())) {
            return new ImportItemResultDTO(item.sourceRecordId(), "MERGED", "skippedDeleted", targetSrc.getMembershipId(), null, "目标主档已删除");
        }
        if (item.mergedLongTermUntil() != null && target.getLongTermUntil() != null
                && !target.getLongTermUntil().equals(item.mergedLongTermUntil())) {
            return new ImportItemResultDTO(item.sourceRecordId(), "MERGED", "conflict", target.getId(), null, "目标已有不同的 longTermUntil，不覆盖");
        }
        if (dryRun) {
            return new ImportItemResultDTO(item.sourceRecordId(), "MERGED", "created", target.getId(), null, "dry-run 将合并写入来源映射");
        }
        if (item.mergedLongTermUntil() != null && target.getLongTermUntil() == null && "PERMANENT".equals(target.getBillingType())) {
            DigitalMembership locked = membershipMapper.findByIdForUpdate(target.getId());
            if (locked != null) {
                locked.setLongTermUntil(item.mergedLongTermUntil());
                membershipMapper.update(locked);
            }
        }
        MembershipImportSource src = new MembershipImportSource();
        src.setSourceSystem(system);
        src.setSourceScope(scope);
        src.setSourceRecordId(item.sourceRecordId());
        src.setSourcePayloadHash(item.sourcePayloadHash());
        src.setMembershipId(target.getId());
        src.setRecordId(null);
        src.setResolution("MERGED");
        importSourceMapper.insert(src);
        return new ImportItemResultDTO(item.sourceRecordId(), "MERGED", "created", target.getId(), null, "已合并");
    }

    // ───────────────────────── 内部辅助 ─────────────────────────

    private Long insertRecordInternal(DigitalMembership m, RecordCreateRequest req, boolean allowMissingPeriodDates) {
        return insertRecordInternal(m, req, allowMissingPeriodDates, true);
    }

    private Long insertRecordInternal(DigitalMembership m, RecordCreateRequest req,
                                      boolean allowMissingPeriodDates, boolean applyBalanceDelta) {
        String rt = req.recordType().trim().toUpperCase(Locale.ROOT);
        String reqHash = (req.clientRequestId() == null || req.clientRequestId().isBlank())
                ? null
                : sha256(m.getId() + "|" + rt + "|" + req.purchaseDate() + "|" + req.originalAmount());
        if (req.clientRequestId() != null && !req.clientRequestId().isBlank()) {
            MembershipRecord dup = recordMapper.findByClientRequestId(req.clientRequestId().trim());
            if (dup != null) {
                if (!Objects.equals(dup.getMembershipId(), m.getId())
                        || (reqHash != null && !reqHash.equals(dup.getClientRequestHash()))) {
                    throw new BizException(ErrorCode.MEMBERSHIP_IDEMPOTENCY_CONFLICT);
                }
                return dup.getId();
            }
        }
        if (req.sourceRecordKey() != null && !req.sourceRecordKey().isBlank()) {
            MembershipRecord dup = recordMapper.findBySourceRecordKey(req.sourceRecordKey().trim());
            if (dup != null) return dup.getId();
        }
        parseEnum(MembershipRecordType.class, rt, "recordType");

        if ("RENEWAL".equals(rt) && !"RECURRING".equals(m.getBillingType())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "仅周期会员支持 RENEWAL 续费记录");
        }
        if ("TOPUP".equals(rt) && !"RECHARGE".equals(m.getBillingType())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "仅充值会员支持 TOPUP 充值记录");
        }
        if ("RENEWAL".equals(rt) && req.expectedCurrentExpireDate() != null
                && !Objects.equals(req.expectedCurrentExpireDate(), m.getCurrentExpireDate())) {
            throw new BizException(ErrorCode.DATE_RANGE_CONFLICT, "当前到期日已变更，请刷新后重试");
        }

        boolean isRecurring = "RECURRING".equals(m.getBillingType());
        boolean enabled = !isRecurring || !Boolean.FALSE.equals(req.isEnabled());
        boolean isPeriodType = isRecurring && ("INITIAL".equals(rt) || "RENEWAL".equals(rt) || "GIFT".equals(rt)
                || ("UPGRADE".equals(rt) && Boolean.TRUE.equals(req.extendsPeriod())));

        if (isPeriodType && !enabled && "AUTO_RENEW".equals(m.getRenewalIntent())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "当前已开启自动续费，请先关闭自动续费后再登记未启用流水");
        }

        if (enabled && req.periodStart() != null && req.periodEnd() != null && req.periodEnd().isBefore(req.periodStart())) {
            throw new BizException(ErrorCode.DATE_RANGE_CONFLICT, "结束日期不能早于开始日期");
        }
        if ("RENEWAL".equals(rt) && enabled && !allowMissingPeriodDates && (req.periodStart() == null || req.periodEnd() == null)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "续费记录必须填写开始日期和最后有效日");
        }
        boolean isCorrection = Boolean.TRUE.equals(req.isCorrection());
        if (isCorrection && (req.notes() == null || req.notes().isBlank())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "纠错覆盖重叠区间必须填写备注原因");
        }
        if (req.exhaustedDate() != null) {
            validateExhaustDate(req.purchaseDate(), req.exhaustedDate());
        }

        List<MembershipRecord> existingBefore = recordMapper.findByMembershipId(m.getId());
        LocalDate curExpBefore = effectiveExpireDate(m, existingBefore);

        NormalizedMoney money = normalizeMoney(req.currency(), req.originalAmount(), req.exchangeRate(), req.amountCny());
        MembershipRecord r = new MembershipRecord();
        r.setMembershipId(m.getId());
        r.setRecordType(rt);
        r.setPlanName(trimOrNull(req.planName()));
        applyPlatform(r, req.platformId());
        r.setPurchaseDate(req.purchaseDate());
        String cycleSnap = isRecurring
                ? (req.billingCycleSnapshot() != null && !req.billingCycleSnapshot().isBlank()
                    ? req.billingCycleSnapshot().trim().toUpperCase(Locale.ROOT)
                    : m.getBillingCycle())
                : null;
        r.setBillingCycleSnapshot(cycleSnap);
        r.setEnabled(enabled);
        if (enabled) {
            r.setActivatedDate(req.activatedDate() != null ? req.activatedDate() : req.purchaseDate());
            r.setPeriodStart(req.periodStart());
            r.setPeriodEnd(req.periodEnd());
            r.setPeriodDays(computePeriodDays(req.periodStart(), req.periodEnd()));
        } else {
            r.setActivatedDate(null);
            r.setPeriodStart(null);
            r.setPeriodEnd(null);
            int days = (req.periodDays() != null && req.periodDays() > 0)
                    ? req.periodDays()
                    : (req.periodStart() != null && req.periodEnd() != null && !req.periodEnd().isBefore(req.periodStart())
                        ? computePeriodDays(req.periodStart(), req.periodEnd())
                        : defaultDaysForCycle(cycleSnap, m.getCycleDays()));
            r.setPeriodDays(days);
        }
        r.setExtendsPeriod(Boolean.TRUE.equals(req.extendsPeriod()));
        r.setExhaustedDate(req.exhaustedDate());
        r.setOriginalAmount(money.originalAmount());
        r.setCurrency(money.currency());
        r.setExchangeRate(money.exchangeRate());
        r.setAmountCny(money.amountCny());
        r.setOrderNo(trimOrNull(req.orderNo()));
        r.setPurchaseUrl(SafeUrlValidator.normalizeHttpUrlOrNull(req.purchaseUrl(), "购买链接"));
        r.setNotes(req.notes());
        r.setSourceRecordKey(trimOrNull(req.sourceRecordKey()));
        r.setClientRequestId(trimOrNull(req.clientRequestId()));
        r.setClientRequestHash(reqHash);

        recordMapper.insert(r);

        if ("RECHARGE".equals(m.getBillingType()) && applyBalanceDelta && isQuotaRecord(r)
                && r.getExhaustedDate() == null && r.getAmountCny() != null) {
            BigDecimal curBal = m.getRemainingBalance() != null ? m.getRemainingBalance() : BigDecimal.ZERO;
            BigDecimal nextBal = clampBalanceNonNegative(curBal.add(r.getAmountCny()));
            m.setRemainingBalance(nextBal);
            membershipMapper.updateRemainingBalance(m.getId(), nextBal);
        }

        boolean applyToExpire = !Boolean.FALSE.equals(req.applyToExpireDate());
        if (isPeriodType && enabled && applyToExpire && r.getPeriodEnd() != null) {
            // 若当前已有持久化的最新有效期且未明确传 periodEnd < curExp（补录历史），则按最新值持久化顺延
            if (curExpBefore == null || !r.getPeriodEnd().isBefore(curExpBefore)) {
                m.setCurrentExpireDate(r.getPeriodEnd());
            } else {
                m.setCurrentExpireDate(curExpBefore);
            }
        }
        recomputeFirstPurchaseDateOnly(m);
        return r.getId();
    }

    private void validateExhaustDate(LocalDate purchaseDate, LocalDate exhaustedDate) {
        if (purchaseDate == null) {
            throw new BizException(ErrorCode.MEMBERSHIP_INVALID_EXHAUST_DATE, "请先补充购买日期再标记用完");
        }
        if (exhaustedDate.isBefore(purchaseDate)) {
            throw new BizException(ErrorCode.MEMBERSHIP_INVALID_EXHAUST_DATE, "用完日期不能早于购买日期");
        }
        if (exhaustedDate.isAfter(todayShanghai())) {
            throw new BizException(ErrorCode.MEMBERSHIP_INVALID_EXHAUST_DATE, "用完日期不能晚于今天");
        }
    }

    private void recomputeFirstPurchaseDateOnly(DigitalMembership m) {
        List<MembershipRecord> recs = recordMapper.findByMembershipId(m.getId());
        LocalDate first = effectiveFirstPurchaseDate(m, recs);
        m.setFirstPurchaseDate(first);
        membershipMapper.updateDerivedDates(m);
    }

    private void recomputeDates(DigitalMembership m) {
        List<MembershipRecord> recs = recordMapper.findByMembershipId(m.getId());
        LocalDate first = effectiveFirstPurchaseDate(m, recs);
        LocalDate expire = effectiveExpireDate(m, recs);
        m.setFirstPurchaseDate(first);
        m.setCurrentExpireDate(expire);
        membershipMapper.updateDerivedDates(m);
    }

    private void applyPlatform(MembershipRecord r, Long platformId) {
        if (platformId == null) {
            r.setPlatformId(null);
            r.setPlatformName(null);
            return;
        }
        DictPlatform p = platformMapper.findById(platformId);
        if (p == null) throw new BizException(ErrorCode.VALIDATION_ERROR, "购买平台不存在");
        r.setPlatformId(platformId);
        r.setPlatformName(p.getName());
    }

    private ListItemDTO toListItem(DigitalMembership m, List<MembershipRecord> recs,
                                   DictMembershipCategory cat, LocalDate today, int defaultRemindDays) {
        LocalDate first = effectiveFirstPurchaseDate(m, recs);
        LocalDate expire = effectiveExpireDate(m, recs);
        String status = deriveStatus(m, recs, today);
        boolean eligible = isRemindEligible(m, expire);
        MembershipExpireLevel lvl = expireLevel(m, expire, today);
        Long daysRemaining = expire == null ? null : ChronoUnit.DAYS.between(today, expire);
        int effDays = m.getRemindDays() != null ? m.getRemindDays() : defaultRemindDays;

        BigDecimal total = BigDecimal.ZERO;
        int pendingFx = 0, missingAmt = 0;
        for (MembershipRecord r : recs) {
            if (r.getAmountCny() != null) total = total.add(r.getAmountCny());
            if (r.getOriginalAmount() == null) missingAmt++;
            else if (!"CNY".equals(r.getCurrency()) && r.getAmountCny() == null) pendingFx++;
        }

        BigDecimal remainingBalance = null;
        String balanceCurrency = null;
        BigDecimal balanceExchangeRate = null;
        if (MembershipBillingType.RECHARGE.name().equals(m.getBillingType())) {
            remainingBalance = m.getRemainingBalance() != null
                    ? clampBalanceNonNegative(m.getRemainingBalance())
                    : sumActiveQuotaCny(recs);
            for (MembershipRecord r : recs) {
                if (r.getCurrency() != null && !"CNY".equalsIgnoreCase(r.getCurrency())) {
                    balanceCurrency = r.getCurrency().trim().toUpperCase(Locale.ROOT);
                    if (r.getExchangeRate() != null && r.getExchangeRate().compareTo(BigDecimal.ZERO) > 0) {
                        balanceExchangeRate = r.getExchangeRate();
                    } else if (r.getAmountCny() != null && r.getOriginalAmount() != null
                            && r.getOriginalAmount().compareTo(BigDecimal.ZERO) > 0) {
                        balanceExchangeRate = r.getAmountCny().divide(r.getOriginalAmount(), 6, RoundingMode.HALF_UP);
                    }
                    break;
                }
            }
        }

        return new ListItemDTO(
                m.getId(), m.getName(), m.getCategoryId(),
                cat == null ? null : cat.getName(), cat == null ? null : cat.getColor(),
                m.getBillingType(), m.getBillingCycle(), status, m.getManualStatus(), m.getRenewalIntent(),
                m.getUsePlatform(), m.getSeatLimit(),
                m.getIcon(), DictIconHelper.toDisplayValue(m.getIcon(), storagePathHelper),
                first, expire, m.getLongTermUntil(), remainingBalance, balanceCurrency, balanceExchangeRate,
                daysRemaining, lvl.name(),
                eligible, Boolean.TRUE.equals(m.getRemindEnabled()), effDays,
                scale2(total), recs.size(), pendingFx, missingAmt,
                computeUseMonths(m, first, today), m.getUpdatedAt()
        );
    }

    private boolean hasAnyActiveQuota(List<MembershipRecord> recs) {
        if (recs == null) return false;
        for (MembershipRecord r : recs) {
            if (isQuotaRecord(r) && r.getExhaustedDate() == null) return true;
        }
        return false;
    }

    private BigDecimal sumActiveQuotaCny(List<MembershipRecord> recs) {
        BigDecimal sum = BigDecimal.ZERO;
        if (recs != null) {
            for (MembershipRecord r : recs) {
                if (isQuotaRecord(r) && r.getExhaustedDate() == null && r.getAmountCny() != null) {
                    sum = sum.add(r.getAmountCny());
                }
            }
        }
        return clampBalanceNonNegative(sum);
    }

    private RecordDTO toRecordDTO(DigitalMembership m, MembershipRecord r, LocalDate today) {
        Boolean isOngoing = null;
        Long durationDays = null;
        BigDecimal avgDaily = null;
        BigDecimal avgMonthly = null;
        if (MembershipBillingType.RECHARGE.name().equals(m.getBillingType()) && isQuotaRecord(r) && r.getPurchaseDate() != null) {
            isOngoing = r.getExhaustedDate() == null;
            LocalDate end = r.getExhaustedDate() != null ? r.getExhaustedDate() : today;
            durationDays = Math.max(0L, ChronoUnit.DAYS.between(r.getPurchaseDate(), end));
            if (r.getAmountCny() != null) {
                long denom = Math.max(1L, durationDays);
                BigDecimal rawDaily = r.getAmountCny().divide(BigDecimal.valueOf(denom), 8, RoundingMode.HALF_UP);
                avgDaily = scale2(rawDaily);
                avgMonthly = scale2(rawDaily.multiply(BigDecimal.valueOf(30)));
            }
        }
        List<AttachmentDTO> atts = attachmentMapper.findByBiz("MEMBERSHIP_RECORD", r.getId()).stream()
                .map(a -> new AttachmentDTO(a.getId(), a.getBizType(), a.getBizId(), a.getFileName(),
                        storagePathHelper.toBrowserUrl(a.getObjectKey()), a.getFileType(), a.getFileSize()))
                .toList();
        return new RecordDTO(
                r.getId(), r.getMembershipId(), r.getRecordType(), r.getPlanName(),
                r.getPlatformId(), r.getPlatformName(), r.getPurchaseDate(), r.getPeriodStart(), r.getPeriodEnd(),
                r.getPeriodDays(), r.getBillingCycleSnapshot(), Boolean.TRUE.equals(r.getExtendsPeriod()),
                !Boolean.FALSE.equals(r.getEnabled()), r.getActivatedDate(),
                r.getExhaustedDate(), isOngoing, durationDays, avgDaily, avgMonthly,
                r.getOriginalAmount(), r.getCurrency(), r.getExchangeRate(), r.getAmountCny(),
                r.getOrderNo(), r.getPurchaseUrl(), r.getNotes(), atts
        );
    }

    private OneTimeStatsDTO computeOneTimeStats(List<MembershipRecord> recs, LocalDate today) {
        int quota = 0, exhausted = 0, active = 0;
        long sumDays = 0, pricedDays = 0;
        int datedExhausted = 0;
        BigDecimal pricedAmount = BigDecimal.ZERO;
        for (MembershipRecord r : recs) {
            if (!isQuotaRecord(r)) continue;
            quota++;
            if (r.getExhaustedDate() == null) {
                active++;
            } else {
                exhausted++;
                if (r.getPurchaseDate() != null) {
                    long d = Math.max(0L, ChronoUnit.DAYS.between(r.getPurchaseDate(), r.getExhaustedDate()));
                    sumDays += d;
                    datedExhausted++;
                    if (r.getAmountCny() != null) {
                        pricedAmount = pricedAmount.add(r.getAmountCny());
                        pricedDays += Math.max(1L, d);
                    }
                }
            }
        }
        Long avgDays = datedExhausted == 0 ? null : Math.round((double) sumDays / datedExhausted);
        BigDecimal weightedMonthly = pricedDays == 0 ? null
                : scale2(pricedAmount.divide(BigDecimal.valueOf(pricedDays), 8, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(30)));
        return new OneTimeStatsDTO(quota, exhausted, active, avgDays, weightedMonthly);
    }

    private PatchSnapshotDTO snapshot(DigitalMembership m) {
        List<MembershipRecord> recs = recordMapper.findByMembershipId(m.getId());
        LocalDate today = todayShanghai();
        BigDecimal bal = MembershipBillingType.RECHARGE.name().equals(m.getBillingType())
                ? (m.getRemainingBalance() != null ? clampBalanceNonNegative(m.getRemainingBalance()) : sumActiveQuotaCny(recs))
                : null;
        return new PatchSnapshotDTO(m.getId(), deriveStatus(m, recs, today), m.getManualStatus(),
                m.getRenewalIntent(), effectiveExpireDate(m, recs), bal, m.getUpdatedAt());
    }

    private boolean matchesKeyword(DigitalMembership m, String kw) {
        return contains(m.getName(), kw)
                || contains(m.getDescription(), kw)
                || contains(m.getNotes(), kw)
                || contains(m.getUsePlatform(), kw);
    }

    private boolean contains(String val, String kw) {
        return val != null && val.toLowerCase(Locale.ROOT).contains(kw);
    }

    private boolean matchesExpireFilter(ListItemDTO dto, String bucket, Integer withinDays, boolean includeOverdue, boolean includeMuted) {
        if (bucket != null && !bucket.isBlank()) {
            return switch (bucket) {
                case "LONG_TERM" -> "PERMANENT".equals(dto.billingType()) && dto.longTermUntil() != null;
                case "OVERDUE" -> "RECURRING".equals(dto.billingType()) && dto.daysRemaining() != null
                        && dto.daysRemaining() < 0 && (includeMuted || dto.isRemindEligible());
                case "WITHIN_7" -> dto.isRemindEligible() && dto.daysRemaining() != null && dto.daysRemaining() >= 0 && dto.daysRemaining() <= 7;
                case "WITHIN_30" -> dto.isRemindEligible() && dto.daysRemaining() != null && dto.daysRemaining() >= 0 && dto.daysRemaining() <= 30;
                case "WITHIN_90" -> dto.isRemindEligible() && dto.daysRemaining() != null && dto.daysRemaining() >= 0 && dto.daysRemaining() <= 90;
                default -> true;
            };
        }
        if (withinDays != null) {
            if (!dto.isRemindEligible() || dto.daysRemaining() == null) return false;
            return (includeOverdue && dto.daysRemaining() < 0) || (dto.daysRemaining() >= 0 && dto.daysRemaining() <= withinDays);
        }
        return true;
    }

    private Comparator<ListItemDTO> buildComparator(String sortBy, boolean asc) {
        return switch (sortBy) {
            case "expireDate" -> Comparator.comparing(ListItemDTO::currentExpireDate,
                    asc ? Comparator.nullsLast(Comparator.<LocalDate>naturalOrder())
                        : Comparator.nullsLast(Comparator.<LocalDate>reverseOrder()))
                    .thenComparingLong(ListItemDTO::id);
            case "totalSpend" -> Comparator.comparing(ListItemDTO::totalSpendCny,
                    asc ? Comparator.naturalOrder() : Comparator.reverseOrder())
                    .thenComparing(ListItemDTO::id, Comparator.reverseOrder());
            case "firstPurchaseDate" -> Comparator.comparing(ListItemDTO::firstPurchaseDate,
                    asc ? Comparator.nullsLast(Comparator.<LocalDate>naturalOrder())
                        : Comparator.nullsLast(Comparator.<LocalDate>reverseOrder()))
                    .thenComparing(ListItemDTO::id, Comparator.reverseOrder());
            default -> Comparator.comparing(ListItemDTO::updatedAt,
                    asc ? Comparator.nullsLast(Comparator.<LocalDateTime>naturalOrder())
                        : Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder()))
                    .thenComparing(ListItemDTO::id, Comparator.reverseOrder());
        };
    }

    private List<TrendBucketDTO> buildContinuousTrend(Map<String, BigDecimal> spend, Map<String, Integer> count,
                                                      String gran, LocalDate from, LocalDate to, LocalDate today) {
        if (spend.isEmpty()) return List.of();
        TreeMap<String, BigDecimal> sorted = new TreeMap<>(spend);
        if ("year".equals(gran)) {
            int start = from != null ? from.getYear() : Integer.parseInt(sorted.firstKey());
            int end = to != null ? to.getYear() : Math.max(Integer.parseInt(sorted.lastKey()), today.getYear());
            List<TrendBucketDTO> out = new ArrayList<>();
            for (int y = start; y <= end; y++) {
                String k = String.valueOf(y);
                out.add(new TrendBucketDTO(k, scale2(sorted.getOrDefault(k, BigDecimal.ZERO)), count.getOrDefault(k, 0)));
            }
            return out;
        }
        YearMonth start = from != null ? YearMonth.from(from) : YearMonth.parse(sorted.firstKey());
        YearMonth end = to != null ? YearMonth.from(to) : YearMonth.from(today);
        if (end.isBefore(YearMonth.parse(sorted.lastKey()))) end = YearMonth.parse(sorted.lastKey());
        List<TrendBucketDTO> out = new ArrayList<>();
        for (YearMonth ym = start; !ym.isAfter(end); ym = ym.plusMonths(1)) {
            String k = ym.toString();
            out.add(new TrendBucketDTO(k, scale2(sorted.getOrDefault(k, BigDecimal.ZERO)), count.getOrDefault(k, 0)));
        }
        return out;
    }

    private Map<Long, DictMembershipCategory> categoryMap() {
        return categoryMapper.findAll().stream().collect(Collectors.toMap(DictMembershipCategory::getId, c -> c));
    }

    private Map<Long, List<MembershipRecord>> groupRecords(List<DigitalMembership> memberships) {
        if (memberships.isEmpty()) return Map.of();
        List<Long> ids = memberships.stream().map(DigitalMembership::getId).toList();
        return recordMapper.findByMembershipIds(ids).stream().collect(Collectors.groupingBy(MembershipRecord::getMembershipId));
    }

    private Map<String, Object> exportMembershipRow(ListItemDTO m) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", m.id()); row.put("name", m.name()); row.put("categoryName", m.categoryName());
        row.put("billingType", m.billingType()); row.put("billingCycle", m.billingCycle());
        row.put("status", m.status()); row.put("renewalIntent", m.renewalIntent());
        row.put("usePlatform", m.usePlatform()); row.put("seatLimit", m.seatLimit());
        row.put("firstPurchaseDate", m.firstPurchaseDate()); row.put("currentExpireDate", m.currentExpireDate());
        row.put("longTermUntil", m.longTermUntil()); row.put("remainingBalance", m.remainingBalance());
        row.put("totalSpendCny", m.totalSpendCny());
        row.put("recordCount", m.recordCount()); row.put("updatedAt", m.updatedAt());
        return row;
    }

    private Map<String, Object> exportRecordRow(MembershipRecord r, String membershipName) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", r.getId()); row.put("membershipId", r.getMembershipId()); row.put("membershipName", membershipName);
        row.put("recordType", r.getRecordType()); row.put("planName", r.getPlanName()); row.put("platformName", r.getPlatformName());
        row.put("purchaseDate", r.getPurchaseDate()); row.put("periodStart", r.getPeriodStart()); row.put("periodEnd", r.getPeriodEnd());
        row.put("exhaustedDate", r.getExhaustedDate()); row.put("originalAmount", r.getOriginalAmount());
        row.put("currency", r.getCurrency()); row.put("exchangeRate", r.getExchangeRate());
        row.put("amountCny", r.getAmountCny()); row.put("orderNo", r.getOrderNo());
        return row;
    }

    private void enforceRevealRateLimit(String sessionKey) {
        String key = (sessionKey == null || sessionKey.isBlank()) ? "default" : sessionKey;
        long now = System.currentTimeMillis();
        long cutoff = now - 60_000L;
        Deque<Long> q = revealHits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst() < cutoff) q.pollFirst();
            if (q.size() >= REVEAL_LIMIT_PER_MIN) {
                throw new BizException(ErrorCode.RATE_LIMIT_EXCEEDED, "激活码查看过于频繁，请稍后再试");
            }
            q.addLast(now);
        }
    }

    private <E extends Enum<E>> E parseEnum(Class<E> type, String value, String field) {
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "非法的 " + field + " 值：" + value);
        }
    }

    private BigDecimal scale2(BigDecimal v) {
        return (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP);
    }

    private String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private String textOrNull(JsonNode node) {
        return (node == null || node.isNull()) ? null : trimOrNull(node.asText());
    }

    private LocalDate dateOrNull(JsonNode node) {
        String t = textOrNull(node);
        return t == null ? null : LocalDate.parse(t);
    }

    private BigDecimal decimalOrNull(JsonNode node) {
        if (node == null || node.isNull()) return null;
        if (node.isNumber()) return node.decimalValue();
        String t = trimOrNull(node.asText());
        return t == null ? null : new BigDecimal(t);
    }

    private String csvVal(Object v) {
        return v == null ? "" : String.valueOf(v);
    }
}

package com.digiledger.backend.service.impl;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.model.entity.DigitalMembership;
import com.digiledger.backend.model.entity.MembershipRecord;
import com.digiledger.backend.model.enums.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 数字会员领域纯函数集合（日期真值表、状态派生、提醒分级、币种归一化、CSV 防注入）。
 */
public final class MembershipDomainSupport {

    public static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    public static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999.99");
    public static final BigDecimal MAX_RATE = new BigDecimal("999999.999999");
    public static final BigDecimal FX_TOLERANCE = new BigDecimal("0.01");
    public static final Set<String> ALLOWED_CURRENCIES = Set.of(
            "CNY", "USD", "HKD", "EUR", "JPY", "GBP", "SGD", "TWD"
    );

    private MembershipDomainSupport() {}

    public static LocalDate todayShanghai() {
        return LocalDate.now(SHANGHAI);
    }

    /** 统一状态派生真值表（手动终态覆盖 > RECURRING 到期 > RECHARGE 额度耗尽 > ACTIVE）。 */
    public static String deriveStatus(DigitalMembership m, List<MembershipRecord> records, LocalDate today) {
        if (m.getManualStatus() != null && !m.getManualStatus().isBlank()) {
            return m.getManualStatus();
        }
        String bt = m.getBillingType();
        if (MembershipBillingType.RECURRING.name().equals(bt)) {
            LocalDate expire = effectiveExpireDate(m, records);
            if (expire != null && expire.isBefore(today)) {
                return MembershipStatus.EXPIRED.name();
            }
            return MembershipStatus.ACTIVE.name();
        }
        if (MembershipBillingType.RECHARGE.name().equals(bt)) {
            long totalQuota = 0;
            long activeQuota = 0;
            if (records != null) {
                for (MembershipRecord r : records) {
                    if (isQuotaRecord(r)) {
                        totalQuota++;
                        if (r.getExhaustedDate() == null) {
                            activeQuota++;
                        }
                    }
                }
            }
            if (totalQuota > 0 && activeQuota == 0) {
                return MembershipStatus.EXHAUSTED.name();
            }
            return MembershipStatus.ACTIVE.name();
        }
        return MembershipStatus.ACTIVE.name();
    }

    /** 校验用户显式提交的剩余余额（必须 >= 0 且不超过金额上限）。 */
    public static BigDecimal normalizeBalance(BigDecimal raw) {
        if (raw == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "剩余余额不能为空");
        }
        if (raw.compareTo(BigDecimal.ZERO) < 0 || raw.compareTo(MAX_AMOUNT) > 0) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "剩余余额不能小于 0 且须在合法范围内");
        }
        return raw.setScale(2, RoundingMode.HALF_UP);
    }

    /** 自动扣减/重算余额时兜底截断至最低 0.00。 */
    public static BigDecimal clampBalanceNonNegative(BigDecimal raw) {
        if (raw == null || raw.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (raw.compareTo(MAX_AMOUNT) > 0) {
            return MAX_AMOUNT.setScale(2, RoundingMode.HALF_UP);
        }
        return raw.setScale(2, RoundingMode.HALF_UP);
    }

    public static boolean isQuotaRecord(MembershipRecord r) {
        return r != null && (MembershipRecordType.INITIAL.name().equals(r.getRecordType())
                || MembershipRecordType.TOPUP.name().equals(r.getRecordType()));
    }

    public static boolean isPeriodAdvancingRecord(MembershipRecord r) {
        if (r == null || r.getPeriodEnd() == null) return false;
        if (Boolean.FALSE.equals(r.getEnabled())) return false;
        String t = r.getRecordType();
        if (MembershipRecordType.INITIAL.name().equals(t)
                || MembershipRecordType.RENEWAL.name().equals(t)
                || MembershipRecordType.GIFT.name().equals(t)) {
            return true;
        }
        return MembershipRecordType.UPGRADE.name().equals(t) && Boolean.TRUE.equals(r.getExtendsPeriod());
    }

    public static boolean isPeriodTypeRecord(MembershipRecord r) {
        if (r == null) return false;
        String t = r.getRecordType();
        if (MembershipRecordType.INITIAL.name().equals(t)
                || MembershipRecordType.RENEWAL.name().equals(t)
                || MembershipRecordType.GIFT.name().equals(t)) {
            return true;
        }
        return MembershipRecordType.UPGRADE.name().equals(t) && Boolean.TRUE.equals(r.getExtendsPeriod());
    }

    public static LocalDate effectiveFirstPurchaseDate(DigitalMembership m, List<MembershipRecord> records) {
        LocalDate min = null;
        if (records != null) {
            for (MembershipRecord r : records) {
                if (r.getPurchaseDate() != null && (min == null || r.getPurchaseDate().isBefore(min))) {
                    min = r.getPurchaseDate();
                }
            }
        }
        return min != null ? min : m.getLegacyFirstPurchaseDate();
    }

    public static LocalDate effectiveExpireDate(DigitalMembership m, List<MembershipRecord> records) {
        if (!MembershipBillingType.RECURRING.name().equals(m.getBillingType())) {
            return null;
        }
        // 优先使用持久化的 current_expire_date（支持手动编辑与增量顺延/扣减）
        if (m.getCurrentExpireDate() != null) {
            return m.getCurrentExpireDate();
        }
        LocalDate max = null;
        if (records != null) {
            for (MembershipRecord r : records) {
                if (isPeriodAdvancingRecord(r) && (max == null || r.getPeriodEnd().isAfter(max))) {
                    max = r.getPeriodEnd();
                }
            }
        }
        return max != null ? max : m.getLegacyExpireDate();
    }

    /** 默认周期天数兜底（用于未启用囤货流水保留时长快照）。 */
    public static int defaultDaysForCycle(String cycle, Integer customDays) {
        if ("YEARLY".equals(cycle)) return 365;
        if ("QUARTERLY".equals(cycle)) return 90;
        if ("CUSTOM".equals(cycle)) return Math.max(1, customDays == null ? 30 : customDays);
        return 30;
    }

    /** 按周期快照或天数，在含端起算日基础上推算最后有效日（含当日）。 */
    public static LocalDate addRecordDuration(LocalDate startInclusive, String cycleSnapshot, Integer periodDays) {
        if (startInclusive == null) return null;
        if (periodDays != null && periodDays > 0 && "CUSTOM".equals(cycleSnapshot)) {
            return startInclusive.plusDays(periodDays - 1L);
        }
        if ("YEARLY".equals(cycleSnapshot)) {
            return startInclusive.plusYears(1).minusDays(1);
        }
        if ("QUARTERLY".equals(cycleSnapshot)) {
            return startInclusive.plusMonths(3).minusDays(1);
        }
        if ("MONTHLY".equals(cycleSnapshot)) {
            return startInclusive.plusMonths(1).minusDays(1);
        }
        int days = Math.max(1, periodDays == null ? 30 : periodDays);
        return startInclusive.plusDays(days - 1L);
    }

    /** 从当前最后有效期减去一笔已启用周期流水的时长（优先按周期单位精确逆推）。 */
    public static LocalDate subtractRecordDuration(LocalDate currentExpire, MembershipRecord r) {
        if (currentExpire == null || r == null) return currentExpire;
        String snap = r.getBillingCycleSnapshot();
        Integer days = r.getPeriodDays();
        if ("YEARLY".equals(snap) && (days == null || (days >= 364 && days <= 367))) {
            return currentExpire.minusYears(1);
        }
        if ("QUARTERLY".equals(snap) && (days == null || (days >= 88 && days <= 93))) {
            return currentExpire.minusMonths(3);
        }
        if ("MONTHLY".equals(snap) && (days == null || (days >= 27 && days <= 32))) {
            return currentExpire.minusMonths(1);
        }
        if (days != null && days > 0) {
            return currentExpire.minusDays(days);
        }
        if (r.getPeriodStart() != null && r.getPeriodEnd() != null && !r.getPeriodEnd().isBefore(r.getPeriodStart())) {
            long span = ChronoUnit.DAYS.between(r.getPeriodStart(), r.getPeriodEnd()) + 1;
            return currentExpire.minusDays(Math.max(1, span));
        }
        return currentExpire;
    }

    /** 计算启用时的起算日：若当前有效（>=启用日），从当前到期日+1顺延；否则从启用日重新起算。 */
    public static LocalDate computeActivationBaseStart(LocalDate currentExpire, LocalDate activatedDate) {
        if (currentExpire != null && !currentExpire.isBefore(activatedDate)) {
            return currentExpire.plusDays(1);
        }
        return activatedDate;
    }

    /** 计算提醒资格。 */
    public static boolean isRemindEligible(DigitalMembership m, LocalDate effectiveExpire) {
        if (!MembershipBillingType.RECURRING.name().equals(m.getBillingType())) return false;
        if (m.getManualStatus() != null && !m.getManualStatus().isBlank()) return false;
        if (effectiveExpire == null) return false;
        if (!Boolean.TRUE.equals(m.getRemindEnabled())) return false;
        String intent = m.getRenewalIntent();
        return !MembershipRenewalIntent.DO_NOT_RENEW.name().equals(intent)
                && !MembershipRenewalIntent.STOPPED.name().equals(intent);
    }

    /** 计算互斥唯一的色级（先排除非周期 -> 再判静音 -> 再按剩余天数分档）。 */
    public static MembershipExpireLevel expireLevel(DigitalMembership m, LocalDate effectiveExpire, LocalDate today) {
        if (!MembershipBillingType.RECURRING.name().equals(m.getBillingType())) {
            return MembershipExpireLevel.NORMAL;
        }
        if (!isRemindEligible(m, effectiveExpire)) {
            return MembershipExpireLevel.MUTED;
        }
        long days = ChronoUnit.DAYS.between(today, effectiveExpire);
        if (days < 0) return MembershipExpireLevel.OVERDUE;
        if (days <= 7) return MembershipExpireLevel.URGENT;
        if (days <= 30) return MembershipExpireLevel.SOON_30;
        if (days <= 90) return MembershipExpireLevel.SOON_90;
        return MembershipExpireLevel.NORMAL;
    }

    public static Integer computeUseMonths(DigitalMembership m, LocalDate firstPurchase, LocalDate today) {
        if (!MembershipBillingType.PERMANENT.name().equals(m.getBillingType()) || firstPurchase == null) {
            return null;
        }
        if (firstPurchase.isAfter(today)) {
            return 0;
        }
        return Math.max(0, (int) Period.between(firstPurchase, today).toTotalMonths());
    }

    /** 含端区间推算排他端周期：[periodStart, periodEndExclusive) -> 可见 periodEnd。 */
    public static LocalDate computePeriodEnd(LocalDate startInclusive, String cycle, Integer customDays) {
        LocalDate endExclusive = switch (cycle) {
            case "MONTHLY" -> startInclusive.plusMonths(1);
            case "QUARTERLY" -> startInclusive.plusMonths(3);
            case "YEARLY" -> startInclusive.plusYears(1);
            case "CUSTOM" -> startInclusive.plusDays(Math.max(1, customDays == null ? 30 : customDays));
            default -> throw new BizException(ErrorCode.VALIDATION_ERROR, "不支持的计费周期：" + cycle);
        };
        return endExclusive.minusDays(1);
    }

    public static Integer computePeriodDays(LocalDate start, LocalDate end) {
        if (start == null || end == null) return null;
        return (int) (ChronoUnit.DAYS.between(start, end) + 1);
    }

    /** 币种与金额归一化（严格防止外币未知汇率默认 1）。 */
    public record NormalizedMoney(String currency, BigDecimal originalAmount, BigDecimal exchangeRate, BigDecimal amountCny) {}

    public static NormalizedMoney normalizeMoney(String rawCurrency, BigDecimal rawOriginal,
                                                 BigDecimal rawRate, BigDecimal rawAmountCny) {
        String cur = (rawCurrency == null || rawCurrency.isBlank()) ? "CNY" : rawCurrency.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_CURRENCIES.contains(cur)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "不支持的币种：" + cur);
        }
        if (rawOriginal != null) {
            if (rawOriginal.compareTo(BigDecimal.ZERO) < 0 || rawOriginal.compareTo(MAX_AMOUNT) > 0) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "实付金额超出合法范围");
            }
            rawOriginal = rawOriginal.setScale(2, RoundingMode.HALF_UP);
        } else {
            return new NormalizedMoney(cur, null, null, null);
        }

        if ("CNY".equals(cur)) {
            return new NormalizedMoney("CNY", rawOriginal, new BigDecimal("1.000000"), rawOriginal);
        }

        // 外币处理
        BigDecimal rate = null;
        BigDecimal cny = null;
        if (rawRate != null) {
            if (rawRate.compareTo(BigDecimal.ZERO) <= 0 || rawRate.compareTo(MAX_RATE) > 0) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "汇率必须大于 0 且在合法范围内");
            }
            rate = rawRate.setScale(6, RoundingMode.HALF_UP);
        }
        if (rawAmountCny != null) {
            if (rawAmountCny.compareTo(BigDecimal.ZERO) < 0 || rawAmountCny.compareTo(MAX_AMOUNT) > 0) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "折算人民币金额超出合法范围");
            }
            cny = rawAmountCny.setScale(2, RoundingMode.HALF_UP);
        }

        if (rate != null && cny != null) {
            BigDecimal expected = rawOriginal.multiply(rate).setScale(2, RoundingMode.HALF_UP);
            if (expected.subtract(cny).abs().compareTo(FX_TOLERANCE) > 0) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "原币金额×汇率与折算 CNY 偏差超过 0.01");
            }
            // 双传通过时以 amountCny 为统计权威值
            return new NormalizedMoney(cur, rawOriginal, rate, cny);
        }
        if (rate != null) {
            return new NormalizedMoney(cur, rawOriginal, rate, rawOriginal.multiply(rate).setScale(2, RoundingMode.HALF_UP));
        }
        if (cny != null) {
            // 仅传实付 CNY 时不反推覆盖汇率
            return new NormalizedMoney(cur, rawOriginal, null, cny);
        }
        // 外币双空：保留 NULL，绝不默认填 1
        return new NormalizedMoney(cur, rawOriginal, null, null);
    }

    /** 预估月均固定订阅费折算（严格仅用流水快照或 period_days，不回退主档可变周期）。 */
    public static BigDecimal toMonthlyRecurring(MembershipRecord r) {
        if (r == null || r.getAmountCny() == null || r.getAmountCny().compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        String snap = r.getBillingCycleSnapshot();
        if (snap != null && !snap.isBlank() && !"NONE".equals(snap)) {
            return switch (snap) {
                case "MONTHLY" -> r.getAmountCny();
                case "QUARTERLY" -> r.getAmountCny().divide(BigDecimal.valueOf(3), 8, RoundingMode.HALF_UP);
                case "YEARLY" -> r.getAmountCny().divide(BigDecimal.valueOf(12), 8, RoundingMode.HALF_UP);
                case "CUSTOM" -> {
                    int days = Math.max(1, r.getPeriodDays() == null ? 30 : r.getPeriodDays());
                    yield r.getAmountCny().multiply(BigDecimal.valueOf(30)).divide(BigDecimal.valueOf(days), 8, RoundingMode.HALF_UP);
                }
                default -> null;
            };
        }
        if (r.getPeriodDays() != null && r.getPeriodDays() > 0) {
            return r.getAmountCny().multiply(BigDecimal.valueOf(30))
                    .divide(BigDecimal.valueOf(r.getPeriodDays()), 8, RoundingMode.HALF_UP);
        }
        return null;
    }

    /** 判断两个闭区间 [s1, e1] 与 [s2, e2] 是否重叠。 */
    public static boolean periodsOverlap(LocalDate s1, LocalDate e1, LocalDate s2, LocalDate e2) {
        if (s1 == null || e1 == null || s2 == null || e2 == null) return false;
        return !e1.isBefore(s2) && !e2.isBefore(s1);
    }

    /** 根据开始日期（含当日）和周期计算自动续费本期的最后有效日（含当日）。 */
    public static LocalDate computeAutoRenewPeriodEnd(LocalDate start, String billingCycle, Integer cycleDays) {
        if (start == null || billingCycle == null) return null;
        return switch (billingCycle) {
            case "MONTHLY" -> start.plusMonths(1).minusDays(1);
            case "QUARTERLY" -> start.plusMonths(3).minusDays(1);
            case "YEARLY" -> start.plusYears(1).minusDays(1);
            case "CUSTOM" -> start.plusDays(Math.max(1, cycleDays == null ? 30 : cycleDays) - 1L);
            default -> null;
        };
    }

    /** 合法组合校验。 */
    public static void validateCombinations(String billingType, String billingCycle, Integer cycleDays,
                                            String renewalIntent, String manualStatus) {
        if ("PERMANENT".equals(billingType)) {
            if (!"NONE".equals(billingCycle)) throw new BizException(ErrorCode.VALIDATION_ERROR, "永久买断的计费周期必须为 NONE");
            if (!"NONE".equals(renewalIntent)) throw new BizException(ErrorCode.VALIDATION_ERROR, "永久买断不支持续费意向");
            if (manualStatus != null && !Set.of("STOPPED", "LOST").contains(manualStatus)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "永久买断手动状态仅支持 STOPPED 或 LOST");
            }
        } else if ("ONE_TIME".equals(billingType)) {
            if (!"NONE".equals(billingCycle)) throw new BizException(ErrorCode.VALIDATION_ERROR, "单次购买的计费周期必须为 NONE");
            if (!"NONE".equals(renewalIntent)) throw new BizException(ErrorCode.VALIDATION_ERROR, "单次购买不支持续费意向");
            if (manualStatus != null && !"STOPPED".equals(manualStatus)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "单次购买手动状态仅支持 STOPPED");
            }
        } else if ("RECHARGE".equals(billingType)) {
            if (!"NONE".equals(billingCycle)) throw new BizException(ErrorCode.VALIDATION_ERROR, "充值会员的计费周期必须为 NONE");
            if (!"NONE".equals(renewalIntent)) throw new BizException(ErrorCode.VALIDATION_ERROR, "充值会员不支持续费意向");
            if (manualStatus != null && !"STOPPED".equals(manualStatus)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "充值会员手动状态仅支持 STOPPED");
            }
        } else if ("RECURRING".equals(billingType)) {
            if (!Set.of("MONTHLY", "QUARTERLY", "YEARLY", "CUSTOM").contains(billingCycle)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "周期会员必须选择合法周期");
            }
            if ("CUSTOM".equals(billingCycle) && (cycleDays == null || cycleDays < 1)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "自定义周期天数必须 >= 1");
            }
            if (!Set.of("AUTO_RENEW", "PLANNED", "DO_NOT_RENEW", "STOPPED").contains(renewalIntent)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "周期会员续费意向不合法");
            }
            if (manualStatus != null && !"STOPPED".equals(manualStatus)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "周期会员手动状态仅支持 STOPPED");
            }
        } else {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "不支持的计费类型：" + billingType);
        }
    }

    /** CSV 公式注入防护（前置 ' 后再 RFC 4180 双引号转义）。 */
    public static String csvSafeText(String value) {
        if (value == null) return "";
        String sanitized = value;
        String trimmed = value.stripLeading();
        if (!trimmed.isEmpty()) {
            char first = trimmed.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@'
                    || first == '\t' || first == '\r' || first == '＝' || first == '＋' || first == '－' || first == '＠') {
                sanitized = "'" + value;
            }
        }
        return '"' + sanitized.replace("\"", "\"\"") + '"';
    }

    public static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest((input == null ? "" : input).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            return "";
        }
    }
}

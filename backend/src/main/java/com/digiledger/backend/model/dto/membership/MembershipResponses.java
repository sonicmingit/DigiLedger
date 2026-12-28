package com.digiledger.backend.model.dto.membership;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 数字会员模块响应 DTO 集合（严格遵守字段最小化：列表项不含 accountHint 与激活码字段）。
 */
public final class MembershipResponses {

    private MembershipResponses() {}

    public record CategoryDTO(
            Long id,
            String code,
            String name,
            String color,
            int sort,
            Integer membershipCount,
            BigDecimal totalSpendCny
    ) {}

    public record AttachmentDTO(
            Long id,
            String bizType,
            Long bizId,
            String fileName,
            String url,
            String fileType,
            Long fileSize
    ) {}

    public record RecordDTO(
            Long id,
            Long membershipId,
            String recordType,
            String planName,
            Long platformId,
            String platformName,
            LocalDate purchaseDate,
            LocalDate periodStart,
            LocalDate periodEnd,
            Integer periodDays,
            String billingCycleSnapshot,
            boolean extendsPeriod,
            boolean isEnabled,
            LocalDate activatedDate,
            LocalDate exhaustedDate,
            Boolean isOngoing,
            Long durationDays,
            BigDecimal avgDailySpendCny,
            BigDecimal avgMonthlySpendCny,
            BigDecimal originalAmount,
            String currency,
            BigDecimal exchangeRate,
            BigDecimal amountCny,
            String orderNo,
            String purchaseUrl,
            String notes,
            List<AttachmentDTO> attachments
    ) {}

    public record OneTimeStatsDTO(
            int quotaCount,
            int exhaustedCount,
            int activeQuotaCount,
            Long avgExhaustDays,
            BigDecimal weightedMonthlySpendCny
    ) {}

    /** 列表 DTO：严格排除 accountHint、hasLicenseKey、licenseKey、licenseKeyEnc。 */
    public record ListItemDTO(
            Long id,
            String name,
            Long categoryId,
            String categoryName,
            String categoryColor,
            String billingType,
            String billingCycle,
            String status,
            String manualStatus,
            String renewalIntent,
            String usePlatform,
            String seatLimit,
            String icon,
            String iconUrl,
            LocalDate firstPurchaseDate,
            LocalDate currentExpireDate,
            LocalDate longTermUntil,
            BigDecimal remainingBalance,
            String balanceCurrency,
            BigDecimal balanceExchangeRate,
            Long daysRemaining,
            String expireLevel,
            boolean isRemindEligible,
            boolean remindEnabled,
            int effectiveRemindDays,
            BigDecimal totalSpendCny,
            int recordCount,
            int pendingFxRecordCount,
            int missingAmountRecordCount,
            Integer useMonths,
            LocalDateTime updatedAt
    ) {}

    public record PageDTO(
            LocalDate asOfDate,
            int total,
            int page,
            int pageSize,
            List<ListItemDTO> items
    ) {}

    public record DetailDTO(
            Long id,
            String name,
            Long categoryId,
            String categoryName,
            String categoryColor,
            String billingType,
            String billingCycle,
            Integer cycleDays,
            String status,
            String manualStatus,
            String renewalIntent,
            String usePlatform,
            String accountHint,
            String loginAccount,
            String loginEmail,
            String loginPhone,
            List<String> quickLoginProviders,
            String quickLoginOther,
            String seatLimit,
            boolean hasLicenseKey,
            String licenseKeyMasked,
            String icon,
            String iconUrl,
            String websiteUrl,
            String externalNoteUrl,
            String description,
            String notes,
            LocalDate firstPurchaseDate,
            LocalDate legacyFirstPurchaseDate,
            LocalDate currentExpireDate,
            LocalDate legacyExpireDate,
            LocalDate longTermUntil,
            BigDecimal remainingBalance,
            String balanceCurrency,
            BigDecimal balanceExchangeRate,
            Long daysRemaining,
            String expireLevel,
            boolean isRemindEligible,
            boolean remindEnabled,
            Integer remindDays,
            int effectiveRemindDays,
            BigDecimal totalSpendCny,
            int recordCount,
            int pendingFxRecordCount,
            int missingAmountRecordCount,
            Integer useMonths,
            OneTimeStatsDTO oneTimeStats,
            List<RecordDTO> records,
            LocalDateTime updatedAt
    ) {}

    public record ExpiringItemDTO(
            Long id,
            String name,
            String categoryName,
            String billingCycle,
            String renewalIntent,
            String icon,
            String iconUrl,
            LocalDate currentExpireDate,
            long daysRemaining,
            String expireLevel,
            BigDecimal lastAmountCny,
            String lastCurrency,
            BigDecimal lastOriginalAmount
    ) {}

    public record ExpiringResponseDTO(
            LocalDate asOfDate,
            int defaultRemindDays,
            int noticeCount,
            int overdueCount,
            int urgentCount,
            int within30Count,
            int within90Count,
            int autoRenewUrgentCount,
            List<ExpiringItemDTO> items
    ) {}

    public record BillingTypeSummaryDTO(
            String billingType,
            int count,
            BigDecimal totalSpendCny
    ) {}

    public record CategorySummaryDTO(
            Long categoryId,
            String categoryCode,
            String categoryName,
            String color,
            int membershipCount,
            BigDecimal totalSpendCny
    ) {}

    public record TrendBucketDTO(
            String bucket,
            BigDecimal amountCny,
            int recordCount
    ) {}

    public record AnnualTopMembershipDTO(
            Long id,
            String name,
            String icon,
            String iconUrl,
            String billingType,
            int recordCount,
            BigDecimal spendCny
    ) {}

    public record AnnualAnalysisDTO(
            int year,
            List<Integer> availableYears,
            BigDecimal totalSpendCny,
            BigDecimal prevYearSpendCny,
            BigDecimal yoyChangeRate,
            int recordCount,
            int membershipCount,
            int newMembershipCount,
            BigDecimal renewalSpendCny,
            BigDecimal initialSpendCny,
            BigDecimal renewalSharePercent,
            BigDecimal avgMonthlySpendCny,
            List<AnnualTopMembershipDTO> topMemberships
    ) {}

    public record SummaryDTO(
            LocalDate asOfDate,
            BigDecimal totalSpendCny,
            BigDecimal undatedSpendCny,
            int undatedRecordCount,
            int totalMembershipCount,
            int activeCount,
            int expiredCount,
            int exhaustedCount,
            int stoppedCount,
            int lostCount,
            int missingAmountRecordCount,
            int pendingFxRecordCount,
            int noRecordMembershipCount,
            BigDecimal estimatedMonthlyRecurringCny,
            BigDecimal estimatedYearlyRecurringCny,
            int activePricedRecurringCount,
            int noticeCount,
            int within30Count,
            int within90Count,
            List<BillingTypeSummaryDTO> byBillingType,
            List<CategorySummaryDTO> byCategory,
            List<TrendBucketDTO> trend,
            AnnualAnalysisDTO annualAnalysis
    ) {}

    public record PatchSnapshotDTO(
            Long id,
            String status,
            String manualStatus,
            String renewalIntent,
            LocalDate currentExpireDate,
            BigDecimal remainingBalance,
            LocalDateTime updatedAt
    ) {}

    public record SettingDTO(int defaultRemindDays) {}

    public record RevealDTO(String licenseKey) {}

    public record ExchangeRateDTO(
            String currency,
            BigDecimal rate,
            String source,
            String updatedAt
    ) {}

    public record ImportItemResultDTO(
            String sourceRecordId,
            String resolution,
            String outcome,
            Long membershipId,
            Long recordId,
            String message
    ) {}

    public record ImportResponseDTO(
            boolean dryRun,
            int total,
            int created,
            int unchanged,
            int conflict,
            int skippedDeleted,
            List<ImportItemResultDTO> results
    ) {}
}

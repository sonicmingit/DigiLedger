package com.digiledger.backend.model.dto.membership;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 数字会员模块请求 DTO 集合（普通 PUT 走 JsonNode 三态更新以严格区分省略 / null / 非空及未知字段）。
 */
public final class MembershipRequests {

    private MembershipRequests() {}

    public record CategoryRequest(
            @Pattern(regexp = "^[a-z0-9_-]{1,64}$", message = "分类编码仅允许小写字母、数字、下划线或短横线")
            String code,
            @NotBlank(message = "分类名称不能为空")
            @Size(max = 100, message = "分类名称不能超过 100 字")
            String name,
            @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "色标格式须为 #RRGGBB")
            String color,
            Integer sort
    ) {}

    public record RecordCreateRequest(
            @Size(max = 64) String clientRequestId,
            @NotBlank(message = "流水类型不能为空") String recordType,
            @Size(max = 200) String planName,
            Long platformId,
            LocalDate purchaseDate,
            LocalDate periodStart,
            LocalDate periodEnd,
            Integer periodDays,
            String billingCycleSnapshot,
            Boolean extendsPeriod,
            Boolean isEnabled,
            LocalDate activatedDate,
            Boolean applyToExpireDate,
            LocalDate exhaustedDate,
            BigDecimal originalAmount,
            @Size(max = 10) String currency,
            BigDecimal exchangeRate,
            BigDecimal amountCny,
            @Size(max = 100) String orderNo,
            @Size(max = 1000) String purchaseUrl,
            @Size(max = 10000) String notes,
            LocalDate expectedCurrentExpireDate,
            Boolean resumeFromStopped,
            String updateRenewalIntent,
            Boolean isCorrection,
            String sourceRecordKey
    ) {}

    public record MembershipCreateRequest(
            @Size(max = 64) String clientRequestId,
            @NotBlank(message = "会员名称不能为空") @Size(max = 200) String name,
            Long categoryId,
            @NotBlank(message = "计费类型不能为空") String billingType,
            String billingCycle,
            @Min(1) @Max(3650) Integer cycleDays,
            String renewalIntent,
            String manualStatus,
            @Size(max = 128) String usePlatform,
            @Size(max = 200) String accountHint,
            @Size(max = 128) String loginAccount,
            @Size(max = 200) String loginEmail,
            @Size(max = 64) String loginPhone,
            List<String> quickLoginProviders,
            @Size(max = 100) String quickLoginOther,
            @Size(max = 100) String seatLimit,
            @Size(max = 500) String icon,
            String licenseKey,
            @Size(max = 500) String websiteUrl,
            @Size(max = 500) String externalNoteUrl,
            @Size(max = 500) String description,
            @Size(max = 10000) String notes,
            LocalDate legacyFirstPurchaseDate,
            LocalDate legacyExpireDate,
            LocalDate longTermUntil,
            BigDecimal remainingBalance,
            Boolean remindEnabled,
            @Min(1) @Max(365) Integer remindDays,
            RecordCreateRequest initialRecord
    ) {}

    public record ActivateRecordRequest(
            LocalDate activatedDate,
            Integer periodDays,
            String billingCycleSnapshot,
            LocalDate periodEnd
    ) {}

    public record IntentRequest(@NotBlank(message = "续费意向不能为空") String renewalIntent) {}

    public record StatusRequest(@NotBlank(message = "状态不能为空") String status) {}

    public record BalanceRequest(
            BigDecimal remainingBalance,
            Boolean exhaustActiveRecords
    ) {}

    public record SettingRequest(@Min(1) @Max(365) int defaultRemindDays) {}

    public record ImportItem(
            @NotBlank String sourceRecordId,
            String sourcePayloadHash,
            @NotBlank String resolution,
            String targetSourceSystem,
            String targetSourceScope,
            String targetSourceRecordId,
            MembershipCreateRequest membership,
            RecordCreateRequest initialRecord,
            LocalDate mergedLongTermUntil
    ) {}

    public record ImportRequest(
            @NotBlank String sourceSystem,
            @NotBlank String sourceScope,
            boolean dryRun,
            List<ImportItem> items
    ) {}
}

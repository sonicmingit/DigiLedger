package com.digiledger.backend.model.entity;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 数字会员主档实体。 */
@Data
public class DigitalMembership {
    private Long id;
    private String name;
    private Long categoryId;
    private String billingType;
    private String billingCycle;
    private Integer cycleDays;
    private String manualStatus;
    private String renewalIntent;
    private String usePlatform;
    private String accountHint;
    private String loginAccount;
    private String loginEmail;
    private String loginPhone;
    private String quickLoginProviders;
    private String quickLoginOther;
    private String seatLimit;
    private String licenseKeyEnc;
    private String licenseKeyLast4;
    private String websiteUrl;
    private String externalNoteUrl;
    private String icon;
    private String description;
    private String notes;
    private LocalDate firstPurchaseDate;
    private LocalDate legacyFirstPurchaseDate;
    private LocalDate currentExpireDate;
    private LocalDate legacyExpireDate;
    private LocalDate longTermUntil;
    private BigDecimal remainingBalance;
    private Boolean remindEnabled;
    private Integer remindDays;
    private String clientRequestId;
    private String clientRequestHash;
    private Boolean deleted;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

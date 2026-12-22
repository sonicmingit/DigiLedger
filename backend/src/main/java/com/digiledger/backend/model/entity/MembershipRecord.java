package com.digiledger.backend.model.entity;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 数字会员消费/续费/充值流水实体。 */
@Data
public class MembershipRecord {
    private Long id;
    private Long membershipId;
    private String recordType;
    private String planName;
    private Long platformId;
    private String platformName;
    private LocalDate purchaseDate;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private Integer periodDays;
    private String billingCycleSnapshot;
    private Boolean extendsPeriod;
    private Boolean enabled;
    private LocalDate activatedDate;
    private LocalDate exhaustedDate;
    private BigDecimal originalAmount;
    private String currency;
    private BigDecimal exchangeRate;
    private BigDecimal amountCny;
    private String orderNo;
    private String purchaseUrl;
    private String notes;
    private String sourceRecordKey;
    private String clientRequestId;
    private String clientRequestHash;
    private Boolean deleted;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

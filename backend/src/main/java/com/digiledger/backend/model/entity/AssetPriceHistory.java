package com.digiledger.backend.model.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 主商品历史价格变动记录实体。
 */
@Data
public class AssetPriceHistory {
    private Long id;
    private Long assetId;
    private BigDecimal price;
    private LocalDate observedDate;
    private Long platformId;
    private String platformName;
    private String productLink;
    /** 相对路径 objectKey 的 JSON 数组 */
    private String attachments;
    private String notes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

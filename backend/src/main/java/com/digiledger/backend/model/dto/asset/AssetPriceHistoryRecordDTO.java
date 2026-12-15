package com.digiledger.backend.model.dto.asset;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 主商品单条历史价格记录视图对象。
 */
public record AssetPriceHistoryRecordDTO(
        Long id,
        Long assetId,
        BigDecimal price,
        LocalDate observedDate,
        Long daysAfterPurchase,
        Long platformId,
        String platformName,
        String productLink,
        List<String> attachments,
        String notes,
        BigDecimal diffFromBaseline,
        BigDecimal diffRateFromBaseline,
        BigDecimal diffFromPrevious,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}

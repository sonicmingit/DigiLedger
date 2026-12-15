package com.digiledger.backend.model.dto.asset;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 主商品历史价格统计摘要。
 */
public record AssetPriceSummaryDTO(
        int recordCount,
        BigDecimal latestPrice,
        LocalDate latestObservedDate,
        BigDecimal changeFromBaseline,
        BigDecimal changeRateFromBaseline,
        BigDecimal lowestPrice,
        LocalDate lowestDate,
        String lowestPlatformName,
        BigDecimal highestPrice,
        LocalDate highestDate,
        BigDecimal maxDropRateFromBaseline
) {
}

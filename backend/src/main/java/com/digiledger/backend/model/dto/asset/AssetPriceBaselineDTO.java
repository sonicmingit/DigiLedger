package com.digiledger.backend.model.dto.asset;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 主商品购入基准价信息（动态来自主商品购买记录）。
 */
public record AssetPriceBaselineDTO(
        BigDecimal price,
        LocalDate purchaseDate,
        String platformName
) {
}

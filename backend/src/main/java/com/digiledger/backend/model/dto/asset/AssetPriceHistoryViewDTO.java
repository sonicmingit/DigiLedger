package com.digiledger.backend.model.dto.asset;

import java.util.List;

/**
 * 主商品历史价格完整视图（包含购入基准、汇总指标与按时间正序排列的记录）。
 */
public record AssetPriceHistoryViewDTO(
        Long assetId,
        AssetPriceBaselineDTO baseline,
        AssetPriceSummaryDTO summary,
        List<AssetPriceHistoryRecordDTO> records
) {
}

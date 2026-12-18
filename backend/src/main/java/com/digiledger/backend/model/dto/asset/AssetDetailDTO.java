package com.digiledger.backend.model.dto.asset;

import com.digiledger.backend.model.dto.dict.BrandDTO;
import com.digiledger.backend.model.dto.upgrade.AssetUpgradeContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 资产详情响应体。
 */
public record AssetDetailDTO(
        Long id,
        String name,
        Long categoryId,
        String categoryPath,
        BrandDTO brand,
        String model,
        String serialNo,
        String specifications,
        List<AssetSpecItemDTO> specItems,
        Long predecessorAssetId,
        AssetPredecessorDTO predecessorAsset,
        AssetUpgradeContext upgradeContext,
        String status,
        LocalDate purchaseDate,
        LocalDate retiredDate,
        String coverImageUrl,
        List<String> imageUrls,
        List<AssetRelatedLinkDTO> relatedLinks,
        Integer manualUseMonths,
        String notes,
        List<TagDTO> tags,
        BigDecimal totalInvest,
        long useDays,
        BigDecimal avgCostPerDay,
        BigDecimal lastNetIncome,
        List<PurchaseDTO> purchases,
        List<SaleDTO> sales
) {
}

package com.digiledger.backend.service;

import com.digiledger.backend.model.dto.asset.AssetBatchUpdateRequest;
import com.digiledger.backend.model.dto.asset.AssetCreateRequest;
import com.digiledger.backend.model.dto.asset.AssetDetailDTO;
import com.digiledger.backend.model.dto.asset.AssetSellRequest;
import com.digiledger.backend.model.dto.asset.AssetSummaryDTO;
import com.digiledger.backend.model.dto.asset.AssetPageDTO;
import com.digiledger.backend.model.dto.asset.AssetPredecessorDTO;
import com.digiledger.backend.model.dto.asset.SaleDTO;

import java.util.List;

public interface AssetService {

    List<AssetSummaryDTO> listAssets(String status, String keyword, Long categoryId, Long brandId, Long platformId, List<Long> tagIds);

    AssetPageDTO pageAssets(String status, String keyword, Long categoryId, Long brandId, Long platformId, List<Long> tagIds,
                            int page, int pageSize, String sortBy, String sortOrder);

    AssetDetailDTO getAssetDetail(Long id);

    List<AssetPredecessorDTO> predecessorOptions(Long categoryId, String keyword, Long excludeId);

    void updateAssetPredecessor(Long id, Long predecessorId);

    Long createAsset(AssetCreateRequest request);

    void updateAsset(Long id, AssetCreateRequest request);

    void deleteAsset(Long id);

    SaleDTO sellAsset(Long id, AssetSellRequest request);

    void updateAssetStatus(Long id, String status);

    void batchUpdateAssets(AssetBatchUpdateRequest request);

    SaleDTO updateSale(Long assetId, Long saleId, AssetSellRequest request);

    void deleteSale(Long assetId, Long saleId);
}

package com.digiledger.backend.service;

import com.digiledger.backend.model.dto.asset.AssetPriceHistoryRecordDTO;
import com.digiledger.backend.model.dto.asset.AssetPriceHistoryRequest;
import com.digiledger.backend.model.dto.asset.AssetPriceHistoryViewDTO;

/**
 * 主商品历史价格变动服务。
 */
public interface AssetPriceHistoryService {

    AssetPriceHistoryViewDTO getPriceHistory(Long assetId);

    AssetPriceHistoryRecordDTO createRecord(Long assetId, AssetPriceHistoryRequest request);

    AssetPriceHistoryRecordDTO updateRecord(Long assetId, Long recordId, AssetPriceHistoryRequest request);

    void deleteRecord(Long assetId, Long recordId);
}

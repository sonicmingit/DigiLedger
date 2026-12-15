package com.digiledger.backend.controller;

import com.digiledger.backend.common.ApiResponse;
import com.digiledger.backend.model.dto.asset.AssetPriceHistoryRecordDTO;
import com.digiledger.backend.model.dto.asset.AssetPriceHistoryRequest;
import com.digiledger.backend.model.dto.asset.AssetPriceHistoryViewDTO;
import com.digiledger.backend.service.AssetPriceHistoryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

/**
 * 主商品历史价格变动接口。
 */
@RestController
@RequestMapping("/api/assets/{assetId}/price-history")
public class AssetPriceHistoryController {

    private final AssetPriceHistoryService priceHistoryService;

    public AssetPriceHistoryController(AssetPriceHistoryService priceHistoryService) {
        this.priceHistoryService = priceHistoryService;
    }

    @GetMapping
    public ApiResponse<AssetPriceHistoryViewDTO> getPriceHistory(
            @PathVariable("assetId") @NotNull @Min(1) Long assetId) {
        return ApiResponse.success(priceHistoryService.getPriceHistory(assetId));
    }

    @PostMapping
    public ApiResponse<AssetPriceHistoryRecordDTO> createRecord(
            @PathVariable("assetId") @NotNull @Min(1) Long assetId,
            @RequestBody @Valid AssetPriceHistoryRequest request) {
        return ApiResponse.success(priceHistoryService.createRecord(assetId, request));
    }

    @PutMapping("/{recordId}")
    public ApiResponse<AssetPriceHistoryRecordDTO> updateRecord(
            @PathVariable("assetId") @NotNull @Min(1) Long assetId,
            @PathVariable("recordId") @NotNull @Min(1) Long recordId,
            @RequestBody @Valid AssetPriceHistoryRequest request) {
        return ApiResponse.success(priceHistoryService.updateRecord(assetId, recordId, request));
    }

    @DeleteMapping("/{recordId}")
    public ApiResponse<Void> deleteRecord(
            @PathVariable("assetId") @NotNull @Min(1) Long assetId,
            @PathVariable("recordId") @NotNull @Min(1) Long recordId) {
        priceHistoryService.deleteRecord(assetId, recordId);
        return ApiResponse.success();
    }
}

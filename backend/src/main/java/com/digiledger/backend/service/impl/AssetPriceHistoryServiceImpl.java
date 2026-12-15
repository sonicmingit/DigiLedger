package com.digiledger.backend.service.impl;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.mapper.AssetMapper;
import com.digiledger.backend.mapper.AssetPriceHistoryMapper;
import com.digiledger.backend.mapper.DictPlatformMapper;
import com.digiledger.backend.mapper.PurchaseMapper;
import com.digiledger.backend.model.dto.asset.AssetPriceBaselineDTO;
import com.digiledger.backend.model.dto.asset.AssetPriceHistoryRecordDTO;
import com.digiledger.backend.model.dto.asset.AssetPriceHistoryRequest;
import com.digiledger.backend.model.dto.asset.AssetPriceHistoryViewDTO;
import com.digiledger.backend.model.dto.asset.AssetPriceSummaryDTO;
import com.digiledger.backend.model.entity.AssetPriceHistory;
import com.digiledger.backend.model.entity.DeviceAsset;
import com.digiledger.backend.model.entity.DictPlatform;
import com.digiledger.backend.model.entity.Purchase;
import com.digiledger.backend.service.AssetPriceHistoryService;
import com.digiledger.backend.util.StoragePathHelper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 主商品历史价格变动服务实现。
 */
@Service
public class AssetPriceHistoryServiceImpl implements AssetPriceHistoryService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final AssetMapper assetMapper;
    private final PurchaseMapper purchaseMapper;
    private final DictPlatformMapper dictPlatformMapper;
    private final AssetPriceHistoryMapper priceHistoryMapper;
    private final ObjectMapper objectMapper;
    private final StoragePathHelper storagePathHelper;

    public AssetPriceHistoryServiceImpl(AssetMapper assetMapper,
                                        PurchaseMapper purchaseMapper,
                                        DictPlatformMapper dictPlatformMapper,
                                        AssetPriceHistoryMapper priceHistoryMapper,
                                        ObjectMapper objectMapper,
                                        StoragePathHelper storagePathHelper) {
        this.assetMapper = assetMapper;
        this.purchaseMapper = purchaseMapper;
        this.dictPlatformMapper = dictPlatformMapper;
        this.priceHistoryMapper = priceHistoryMapper;
        this.objectMapper = objectMapper;
        this.storagePathHelper = storagePathHelper;
    }

    @Override
    public AssetPriceHistoryViewDTO getPriceHistory(Long assetId) {
        DeviceAsset asset = requireAsset(assetId);
        return buildView(asset);
    }

    @Override
    @Transactional
    public AssetPriceHistoryRecordDTO createRecord(Long assetId, AssetPriceHistoryRequest request) {
        DeviceAsset asset = requireAsset(assetId);
        AssetPriceHistory record = new AssetPriceHistory();
        record.setAssetId(assetId);
        applyRequest(record, request);
        priceHistoryMapper.insert(record);
        return findRecordInView(asset, record.getId());
    }

    @Override
    @Transactional
    public AssetPriceHistoryRecordDTO updateRecord(Long assetId, Long recordId, AssetPriceHistoryRequest request) {
        DeviceAsset asset = requireAsset(assetId);
        AssetPriceHistory existing = requireOwnedRecord(assetId, recordId);
        applyRequest(existing, request);
        priceHistoryMapper.update(existing);
        return findRecordInView(asset, existing.getId());
    }

    @Override
    @Transactional
    public void deleteRecord(Long assetId, Long recordId) {
        requireAsset(assetId);
        AssetPriceHistory existing = requireOwnedRecord(assetId, recordId);
        priceHistoryMapper.deleteById(existing.getId());
    }

    private DeviceAsset requireAsset(Long assetId) {
        return Optional.ofNullable(assetMapper.findById(assetId))
                .orElseThrow(() -> new BizException(ErrorCode.ASSET_NOT_FOUND));
    }

    private AssetPriceHistory requireOwnedRecord(Long assetId, Long recordId) {
        AssetPriceHistory existing = Optional.ofNullable(priceHistoryMapper.findById(recordId))
                .orElseThrow(() -> new BizException(ErrorCode.PRICE_HISTORY_NOT_FOUND));
        if (!Objects.equals(existing.getAssetId(), assetId)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "价格记录不属于当前物品");
        }
        return existing;
    }

    private void applyRequest(AssetPriceHistory target, AssetPriceHistoryRequest request) {
        if (request == null || request.getPrice() == null || request.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "观测价格必须大于或等于 0");
        }
        if (request.getObservedDate() == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "发现日期不能为空");
        }
        target.setPrice(request.getPrice());
        target.setObservedDate(request.getObservedDate());
        if (request.getPlatformId() != null) {
            DictPlatform platform = Optional.ofNullable(dictPlatformMapper.findById(request.getPlatformId()))
                    .orElseThrow(() -> new BizException(ErrorCode.VALIDATION_ERROR, "发现平台不存在"));
            target.setPlatformId(platform.getId());
            target.setPlatformName(platform.getName());
        } else {
            target.setPlatformId(null);
            target.setPlatformName(trimToNull(request.getPlatformName()));
        }
        target.setProductLink(trimToNull(request.getProductLink()));
        target.setAttachments(toJson(request.getAttachments()));
        target.setNotes(trimToNull(request.getNotes()));
    }

    private AssetPriceHistoryRecordDTO findRecordInView(DeviceAsset asset, Long recordId) {
        AssetPriceHistoryViewDTO view = buildView(asset);
        return view.records().stream()
                .filter(item -> Objects.equals(item.id(), recordId))
                .findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.PRICE_HISTORY_NOT_FOUND));
    }

    private AssetPriceHistoryViewDTO buildView(DeviceAsset asset) {
        List<Purchase> purchases = Optional.ofNullable(purchaseMapper.findByAssetId(asset.getId())).orElse(List.of());
        AssetPriceBaselineDTO baseline = resolveBaseline(asset, purchases);
        List<AssetPriceHistory> entities = Optional.ofNullable(priceHistoryMapper.findByAssetId(asset.getId())).orElse(List.of());

        List<AssetPriceHistoryRecordDTO> recordDTOs = new ArrayList<>(entities.size());
        BigDecimal baselinePrice = baseline == null ? null : baseline.price();
        LocalDate baselineDate = baseline == null ? null : baseline.purchaseDate();
        BigDecimal previousPrice = baselinePrice;

        BigDecimal lowestPrice = baselinePrice;
        LocalDate lowestDate = baselineDate;
        String lowestPlatform = baseline == null ? null : baseline.platformName();
        BigDecimal highestPrice = baselinePrice;
        LocalDate highestDate = baselineDate;

        for (AssetPriceHistory entity : entities) {
            BigDecimal price = entity.getPrice();
            Long daysAfterPurchase = (baselineDate != null && entity.getObservedDate() != null)
                    ? ChronoUnit.DAYS.between(baselineDate, entity.getObservedDate())
                    : null;
            BigDecimal diffFromBaseline = baselinePrice != null && price != null
                    ? price.subtract(baselinePrice)
                    : null;
            BigDecimal diffRateFromBaseline = calculateRate(diffFromBaseline, baselinePrice);
            BigDecimal diffFromPrevious = previousPrice != null && price != null
                    ? price.subtract(previousPrice)
                    : null;

            recordDTOs.add(new AssetPriceHistoryRecordDTO(
                    entity.getId(),
                    entity.getAssetId(),
                    price,
                    entity.getObservedDate(),
                    daysAfterPurchase,
                    entity.getPlatformId(),
                    entity.getPlatformName(),
                    entity.getProductLink(),
                    storagePathHelper.toBrowserUrls(parseStringList(entity.getAttachments())),
                    entity.getNotes(),
                    diffFromBaseline,
                    diffRateFromBaseline,
                    diffFromPrevious,
                    entity.getCreatedAt(),
                    entity.getUpdatedAt()
            ));

            if (price != null) {
                previousPrice = price;
                if (lowestPrice == null || price.compareTo(lowestPrice) <= 0) {
                    lowestPrice = price;
                    lowestDate = entity.getObservedDate();
                    lowestPlatform = entity.getPlatformName();
                }
                if (highestPrice == null || price.compareTo(highestPrice) > 0) {
                    highestPrice = price;
                    highestDate = entity.getObservedDate();
                }
            }
        }

        AssetPriceHistoryRecordDTO latest = recordDTOs.isEmpty() ? null : recordDTOs.get(recordDTOs.size() - 1);
        BigDecimal maxDropRate = (baselinePrice != null && lowestPrice != null)
                ? calculateRate(lowestPrice.subtract(baselinePrice), baselinePrice)
                : null;

        AssetPriceSummaryDTO summary = new AssetPriceSummaryDTO(
                recordDTOs.size(),
                latest == null ? null : latest.price(),
                latest == null ? null : latest.observedDate(),
                latest == null ? null : latest.diffFromBaseline(),
                latest == null ? null : latest.diffRateFromBaseline(),
                lowestPrice,
                lowestDate,
                lowestPlatform,
                highestPrice,
                highestDate,
                maxDropRate
        );

        return new AssetPriceHistoryViewDTO(asset.getId(), baseline, summary, recordDTOs);
    }

    private AssetPriceBaselineDTO resolveBaseline(DeviceAsset asset, List<Purchase> purchases) {
        Purchase primary = purchases.stream()
                .filter(p -> "PRIMARY".equals(p.getType()))
                .min(Comparator.comparing(Purchase::getPurchaseDate, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Purchase::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .orElse(null);
        if (primary == null || primary.getPrice() == null) {
            return null;
        }
        LocalDate date = primary.getPurchaseDate() != null ? primary.getPurchaseDate() : asset.getPurchaseDate();
        String platform = StringUtils.hasText(primary.getPlatformName())
                ? primary.getPlatformName()
                : trimToNull(primary.getSeller());
        return new AssetPriceBaselineDTO(primary.getPrice(), date, platform);
    }

    public static BigDecimal calculateRate(BigDecimal diff, BigDecimal base) {
        if (diff == null || base == null || base.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return diff.multiply(HUNDRED).divide(base, 1, RoundingMode.HALF_UP);
    }

    private List<String> parseStringList(String jsonArray) {
        if (!StringUtils.hasText(jsonArray)) {
            return Collections.emptyList();
        }
        try {
            List<String> values = objectMapper.readValue(
                    jsonArray,
                    objectMapper.getTypeFactory().constructCollectionType(List.class, String.class)
            );
            return storagePathHelper.toObjectKeys(values);
        } catch (JsonProcessingException e) {
            return Collections.emptyList();
        }
    }

    private String toJson(List<String> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        List<String> objectKeys = storagePathHelper.toObjectKeys(values);
        if (objectKeys.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(objectKeys);
        } catch (JsonProcessingException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "附件序列化失败");
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

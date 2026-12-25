package com.digiledger.backend.service.impl;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.mapper.AssetMapper;
import com.digiledger.backend.mapper.AssetPriceHistoryMapper;
import com.digiledger.backend.mapper.AssetTagMapMapper;
import com.digiledger.backend.mapper.DictBrandMapper;
import com.digiledger.backend.mapper.DictCategoryMapper;
import com.digiledger.backend.mapper.DictPlatformMapper;
import com.digiledger.backend.mapper.DictTagMapper;
import com.digiledger.backend.mapper.PurchaseMapper;
import com.digiledger.backend.mapper.SaleMapper;
import com.digiledger.backend.model.dto.asset.*;
import com.digiledger.backend.model.dto.dict.BrandDTO;
import com.digiledger.backend.model.dto.upgrade.AssetUpgradeContext;
import com.digiledger.backend.model.entity.AssetPriceHistory;
import com.digiledger.backend.model.entity.AssetTagMap;
import com.digiledger.backend.model.entity.DeviceAsset;
import com.digiledger.backend.model.entity.DictBrand;
import com.digiledger.backend.model.entity.DictCategory;
import com.digiledger.backend.model.entity.DictPlatform;
import com.digiledger.backend.model.entity.DictTag;
import com.digiledger.backend.model.entity.Purchase;
import com.digiledger.backend.model.entity.Sale;
import com.digiledger.backend.model.enums.SaleScope;
import com.digiledger.backend.service.AssetService;
import com.digiledger.backend.service.EquipUpgradeService;
import com.digiledger.backend.util.AssetSpecificationCodec;
import com.digiledger.backend.util.DictIconHelper;
import com.digiledger.backend.util.StoragePathHelper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 资产服务实现，涵盖 CRUD、指标计算与售出向导。
 */
@Service
public class AssetServiceImpl implements AssetService {

    private static final List<String> VALID_STATUSES = List.of("使用中", "已闲置", "待出售", "已出售", "已丢弃");

    private final AssetMapper assetMapper;
    private final EquipUpgradeService upgradeService;
    private final PurchaseMapper purchaseMapper;
    private final SaleMapper saleMapper;
    private final DictCategoryMapper dictCategoryMapper;
    private final DictBrandMapper dictBrandMapper;
    private final DictPlatformMapper dictPlatformMapper;
    private final DictTagMapper dictTagMapper;
    private final AssetTagMapMapper assetTagMapMapper;
    private final AssetPriceHistoryMapper assetPriceHistoryMapper;
    private final ObjectMapper objectMapper;
    private final StoragePathHelper storagePathHelper;

    @Autowired
    public AssetServiceImpl(AssetMapper assetMapper,
                            EquipUpgradeService upgradeService,
                            PurchaseMapper purchaseMapper,
                            SaleMapper saleMapper,
                            DictCategoryMapper dictCategoryMapper,
                            DictBrandMapper dictBrandMapper,
                            DictPlatformMapper dictPlatformMapper,
                            DictTagMapper dictTagMapper,
                            AssetTagMapMapper assetTagMapMapper,
                            AssetPriceHistoryMapper assetPriceHistoryMapper,
                            ObjectMapper objectMapper,
                            StoragePathHelper storagePathHelper) {
        this.assetMapper = assetMapper;
        this.upgradeService = upgradeService;
        this.purchaseMapper = purchaseMapper;
        this.saleMapper = saleMapper;
        this.dictCategoryMapper = dictCategoryMapper;
        this.dictBrandMapper = dictBrandMapper;
        this.dictPlatformMapper = dictPlatformMapper;
        this.dictTagMapper = dictTagMapper;
        this.assetTagMapMapper = assetTagMapMapper;
        this.assetPriceHistoryMapper = assetPriceHistoryMapper;
        this.objectMapper = objectMapper;
        this.storagePathHelper = storagePathHelper;
    }

    public AssetServiceImpl(AssetMapper assetMapper,
                            EquipUpgradeService upgradeService,
                            PurchaseMapper purchaseMapper,
                            SaleMapper saleMapper,
                            DictCategoryMapper dictCategoryMapper,
                            DictBrandMapper dictBrandMapper,
                            DictPlatformMapper dictPlatformMapper,
                            DictTagMapper dictTagMapper,
                            AssetTagMapMapper assetTagMapMapper,
                            ObjectMapper objectMapper,
                            StoragePathHelper storagePathHelper) {
        this(assetMapper, upgradeService, purchaseMapper, saleMapper, dictCategoryMapper,
                dictBrandMapper, dictPlatformMapper, dictTagMapper, assetTagMapMapper, null,
                objectMapper, storagePathHelper);
    }

    @Override
    public List<AssetSummaryDTO> listAssets(String status, String keyword, Long categoryId, Long brandId, Long platformId, List<Long> tagIds) {
        if (categoryId != null) {
            Optional.ofNullable(dictCategoryMapper.findById(categoryId))
                    .orElseThrow(() -> new BizException(ErrorCode.VALIDATION_ERROR, "类别不存在"));
        }
        if (platformId != null) {
            Optional.ofNullable(dictPlatformMapper.findById(platformId))
                    .orElseThrow(() -> new BizException(ErrorCode.VALIDATION_ERROR, "平台不存在"));
        }
        if (brandId != null) {
            Optional.ofNullable(dictBrandMapper.findById(brandId))
                    .orElseThrow(() -> new BizException(ErrorCode.VALIDATION_ERROR, "品牌不存在"));
        }
        List<Long> normalizedTagIds = tagIds == null ? null : validateTagIds(tagIds);
        String categoryLike = buildCategoryLikePattern(categoryId, true);
        String categorySuffix = buildCategoryLikePattern(categoryId, false);
        List<DeviceAsset> assets = assetMapper.findAll(status, keyword, categoryId, categoryLike, categorySuffix,
                brandId, platformId, normalizedTagIds, normalizedTagIds == null ? null : normalizedTagIds.size());
        Map<Long, List<AssetPriceHistory>> priceHistoryByAsset = loadPriceHistoriesByAsset(assets);
        return assets.stream()
                .map(asset -> {
                    List<Purchase> purchases = purchaseMapper.findByAssetId(asset.getId());
                    List<Sale> sales = saleMapper.findByAssetId(asset.getId());
                    List<TagDTO> tags = toTagDTOs(dictTagMapper.findByAssetId(asset.getId()));
                    List<AssetPriceHistory> priceHistories = priceHistoryByAsset.getOrDefault(asset.getId(), List.of());
                    return buildSummary(asset, purchases, sales, tags, priceHistories);
                })
                .collect(Collectors.toList());
    }

    @Override
    public AssetPageDTO pageAssets(String status, String keyword, Long categoryId, Long brandId, Long platformId, List<Long> tagIds,
                                   int page, int pageSize, String sortBy, String sortOrder) {
        List<AssetSummaryDTO> all = new ArrayList<>(listAssets(status, keyword, categoryId, brandId, platformId, tagIds));
        Comparator<AssetSummaryDTO> comparator = switch (sortBy == null ? "purchaseDate" : sortBy) {
            case "name" -> Comparator.comparing(AssetSummaryDTO::name, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "status" -> Comparator.comparing(AssetSummaryDTO::status, Comparator.nullsLast(String::compareTo));
            case "useDays" -> Comparator.comparing(AssetSummaryDTO::useDays, Comparator.nullsLast(Comparator.naturalOrder()));
            case "avgCostPerDay" -> Comparator.comparing(AssetSummaryDTO::avgCostPerDay, Comparator.nullsLast(Comparator.naturalOrder()));
            case "totalInvest" -> Comparator.comparing(AssetSummaryDTO::totalInvest, Comparator.nullsLast(Comparator.naturalOrder()));
            default -> Comparator.comparing(AssetSummaryDTO::purchaseDate, Comparator.nullsLast(Comparator.naturalOrder()));
        };
        if (!"asc".equalsIgnoreCase(sortOrder)) comparator = comparator.reversed();
        all.sort(comparator.thenComparing(AssetSummaryDTO::id, Comparator.reverseOrder()));
        long total = all.size();
        int from = Math.min((page - 1) * pageSize, all.size());
        int to = Math.min(from + pageSize, all.size());
        return new AssetPageDTO(all.subList(from, to), total, page, pageSize);
    }

    @Override
    @Transactional(readOnly = true)
    public AssetDetailDTO getAssetDetail(Long id) {
        DeviceAsset asset = Optional.ofNullable(assetMapper.findById(id))
                .orElseThrow(() -> new BizException(ErrorCode.ASSET_NOT_FOUND));
        List<Purchase> purchases = purchaseMapper.findByAssetId(id);
        List<Sale> sales = saleMapper.findByAssetId(id);
        List<TagDTO> tags = toTagDTOs(dictTagMapper.findByAssetId(id));
        DictBrand brand = asset.getBrandId() == null ? null : dictBrandMapper.findById(asset.getBrandId());

        AssetMetrics metrics = calculateMetrics(asset, purchases, sales);
        AssetUpgradeContext upgradeContext = upgradeService.getAssetUpgradeContext(id);
        Long predecessorId = effectivePredecessor(asset, upgradeContext);
        return new AssetDetailDTO(
                asset.getId(),
                asset.getName(),
                asset.getCategoryId(),
                asset.getCategoryPath(),
                toBrandDTO(brand, asset.getBrand()),
                asset.getModel(),
                asset.getSerialNo(),
                asset.getSpecifications(),
                AssetSpecificationCodec.parse(asset.getSpecifications()),
                predecessorId,
                buildPredecessor(predecessorId, primaryPurchase(purchases)),
                upgradeContext,
                asset.getStatus(),
                asset.getPurchaseDate(),
                asset.getRetiredDate(),
                storagePathHelper.toBrowserUrl(asset.getCoverImageUrl()),
                galleryUrls(asset),
                parseRelatedLinks(asset.getRelatedLinks()),
                asset.getManualUseMonths(),
                asset.getNotes(),
                tags,
                metrics.totalInvest,
                metrics.useDays,
                metrics.avgCostPerDay,
                metrics.lastNetIncome,
                purchases.stream().map(this::toPurchaseDTO).toList(),
                sales.stream().map(sale -> toSaleDTO(sale, asset, purchases)).toList()
        );
    }

    @Override
    public List<AssetPredecessorDTO> predecessorOptions(Long categoryId, String keyword, Long excludeId) {
        if (categoryId == null || dictCategoryMapper.findById(categoryId) == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "请先选择有效分类");
        }
        boolean routeManaged = excludeId != null && upgradeService.getAssetUpgradeContext(excludeId).managedByRoute();
        return assetMapper.findPredecessorOptions(categoryId, keyword == null ? null : keyword.trim(), excludeId)
                .stream().filter(candidate -> routeManaged || !leadsTo(candidate, excludeId))
                .map(candidate -> predecessorSummary(candidate, null)).toList();
    }

    @Override
    @Transactional
    public void updateAssetPredecessor(Long id, Long predecessorId) {
        assetMapper.lockUpgradeRelationships();
        DeviceAsset asset = assetMapper.findByIdForUpdate(id);
        if (asset == null) throw new BizException(ErrorCode.ASSET_NOT_FOUND);
        if (upgradeService.getAssetUpgradeContext(id).managedByRoute()) {
            upgradeService.updateAssetPredecessor(id, predecessorId);
            return;
        }
        validatePredecessor(id, asset.getCategoryId(), predecessorId);
        assetMapper.updatePredecessor(id, predecessorId);
    }

    private boolean leadsTo(DeviceAsset candidate, Long targetId) {
        Set<Long> visited = new HashSet<>();
        while (candidate != null) {
            if (Objects.equals(candidate.getId(), targetId) || !visited.add(candidate.getId())) return true;
            candidate = candidate.getPredecessorAssetId() == null ? null
                    : assetMapper.findById(candidate.getPredecessorAssetId());
        }
        return false;
    }

    private Long effectivePredecessor(DeviceAsset asset, AssetUpgradeContext context) {
        return context.managedByRoute() ? context.predecessorAssetId() : asset.getPredecessorAssetId();
    }

    private AssetPredecessorDTO buildPredecessor(Long predecessorId, Purchase currentPrimary) {
        if (predecessorId == null) return null;
        DeviceAsset predecessor = assetMapper.findById(predecessorId);
        return predecessor == null ? null : predecessorSummary(predecessor, currentPrimary);
    }

    private Purchase primaryPurchase(List<Purchase> purchases) {
        return purchases.stream().filter(p -> "PRIMARY".equals(p.getType()))
                .min(Comparator.comparing(Purchase::getPurchaseDate, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Purchase::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .orElse(null);
    }

    private AssetPredecessorDTO predecessorSummary(DeviceAsset predecessor, Purchase currentPrimary) {
        Purchase previousPrimary = primaryPurchase(purchaseMapper.findByAssetId(predecessor.getId()));
        BigDecimal price = previousPrimary == null ? null : previousPrimary.getPrice();
        LocalDate date = previousPrimary == null ? null : previousPrimary.getPurchaseDate();
        BigDecimal delta = currentPrimary == null || currentPrimary.getPrice() == null || price == null ? null
                : currentPrimary.getPrice().subtract(price);
        Long gap = currentPrimary == null || currentPrimary.getPurchaseDate() == null || date == null ? null
                : ChronoUnit.DAYS.between(date, currentPrimary.getPurchaseDate());
        return new AssetPredecessorDTO(predecessor.getId(), predecessor.getName(), predecessor.getCategoryId(),
                predecessor.getCategoryPath(), predecessor.getBrand(), predecessor.getModel(), predecessor.getStatus(),
                storagePathHelper.toBrowserUrl(predecessor.getCoverImageUrl()), price, date, delta, gap);
    }

    /** 锁住关联链，避免并发编辑互相引用；同类别、非自身、无循环。 */
    private void validatePredecessor(Long assetId, Long categoryId, Long predecessorId) {
        Set<Long> visited = new HashSet<>();
        Long cursor = predecessorId;
        while (cursor != null) {
            if (Objects.equals(cursor, assetId)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "上代产品不能关联自身或形成循环");
            }
            if (!visited.add(cursor)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "上代产品关联链存在循环");
            }
            DeviceAsset predecessor = assetMapper.findByIdForUpdate(cursor);
            if (predecessor == null) throw new BizException(ErrorCode.VALIDATION_ERROR, "上代产品不存在或已被删除");
            if (Objects.equals(cursor, predecessorId) && !Objects.equals(predecessor.getCategoryId(), categoryId)) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "上代产品必须与当前物品同类别，请重新选择或取消关联");
            }
            cursor = predecessor.getPredecessorAssetId();
        }
    }

    @Override
    @Transactional
    public Long createAsset(AssetCreateRequest request) {
        assetMapper.lockUpgradeRelationships();
        validateDates(request);
        Map<Long, DictCategory> categoryMap = loadCategoryMap();
        DictCategory category = resolveCategory(request.getCategoryId(), categoryMap);
        String categoryPath = buildCategoryPath(category.getId(), categoryMap);
        DictBrand brand = resolveBrand(request.getBrandId());
        List<Long> tagIds = validateTagIds(request.getTagIds());
        DeviceAsset asset = buildDeviceAsset(request, category, categoryPath, brand);
        validatePredecessor(null, category.getId(), asset.getPredecessorAssetId());
        assetMapper.insert(asset);
        persistTags(asset.getId(), tagIds);
        persistPurchases(asset.getId(), request.getPurchases(), new HashMap<>());
        refreshPrimaryPurchase(asset.getId());
        return asset.getId();
    }

    @Override
    @Transactional
    public void updateAsset(Long id, AssetCreateRequest request) {
        assetMapper.lockUpgradeRelationships();
        DeviceAsset existing = Optional.ofNullable(assetMapper.findById(id))
                .orElseThrow(() -> new BizException(ErrorCode.ASSET_NOT_FOUND));
        if (existing.getPredecessorAssetId() != null || request.getPredecessorAssetId() != null
                || !Objects.equals(existing.getCategoryId(), request.getCategoryId())) {
            existing = Optional.ofNullable(assetMapper.findByIdForUpdate(id))
                    .orElseThrow(() -> new BizException(ErrorCode.ASSET_NOT_FOUND));
        }
        validateDates(request);
        Map<Long, DictCategory> categoryMap = loadCategoryMap();
        DictCategory category = resolveCategory(request.getCategoryId(), categoryMap);
        String categoryPath = buildCategoryPath(category.getId(), categoryMap);
        DictBrand brand = resolveBrand(request.getBrandId());
        List<Long> tagIds = validateTagIds(request.getTagIds());
        DeviceAsset asset = buildDeviceAsset(request, category, categoryPath, brand);
        asset.setId(id);
        AssetUpgradeContext upgradeContext = upgradeService.getAssetUpgradeContext(id);
        boolean changeRoutePredecessor = upgradeContext.managedByRoute() && request.isPredecessorAssetSpecified()
                && !Objects.equals(request.getPredecessorAssetId(), effectivePredecessor(existing, upgradeContext));
        if (!request.isPredecessorAssetSpecified() || upgradeContext.managedByRoute()) {
            asset.setPredecessorAssetId(existing.getPredecessorAssetId());
        }
        validatePredecessor(id, category.getId(), asset.getPredecessorAssetId());
        if (!Objects.equals(existing.getCategoryId(), category.getId())
                && !assetMapper.findSuccessorsInOtherCategoriesForUpdate(id, category.getId()).isEmpty()) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "该物品已被关联为上代产品，请先解除关联再修改分类");
        }
        assetMapper.update(asset);
        if (changeRoutePredecessor) {
            if (!upgradeContext.editable()) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "请在升级路线中调整该物品的前代");
            }
            upgradeService.updateAssetPredecessor(id, request.getPredecessorAssetId());
        }
        persistTags(id, tagIds);
        syncPurchases(id, request.getPurchases(), new HashMap<>());
        refreshPrimaryPurchase(id);
        // 状态变化若为已丢弃则重置售出记录
        if ("已丢弃".equals(asset.getStatus())) {
            saleMapper.deleteByAsset(id);
        }
    }

    @Override
    @Transactional
    public void deleteAsset(Long id) {
        assetMapper.lockUpgradeRelationships();
        DeviceAsset asset = Optional.ofNullable(assetMapper.findById(id))
                .orElseThrow(() -> new BizException(ErrorCode.ASSET_NOT_FOUND));
        List<Purchase> purchases = purchaseMapper.findByAssetId(id);
        boolean hasOnlyPrimaryPurchase = purchases.size() == 1
                && "PRIMARY".equals(purchases.get(0).getType());
        if (saleMapper.countByAsset(id) > 0 || (!purchases.isEmpty() && !hasOnlyPrimaryPurchase)) {
            throw new BizException(ErrorCode.ASSET_DELETE_CONFLICT);
        }
        if (hasOnlyPrimaryPurchase) {
            purchaseMapper.delete(purchases.get(0).getId());
        }
        // 删除资产本身
        assetMapper.delete(asset.getId());
    }

    @Override
    @Transactional
    public SaleDTO sellAsset(Long id, AssetSellRequest request) {
        DeviceAsset asset = Optional.ofNullable(assetMapper.findByIdForUpdate(id))
                .orElseThrow(() -> new BizException(ErrorCode.ASSET_NOT_FOUND));
        SaleScope saleScope = Optional.ofNullable(request.getSaleScope()).orElse(SaleScope.ASSET);
        LocalDate purchaseDate = Optional.ofNullable(asset.getPurchaseDate()).orElse(request.getSaleDate());
        // 配件可能早于主物品购买，配件出售的日期下限在 applySaleRequest 中按配件自身购买日期校验。
        if (saleScope == SaleScope.ASSET && request.getSaleDate().isBefore(purchaseDate)) {
            throw new BizException(ErrorCode.DATE_RANGE_CONFLICT, "售出日期不能早于购买日期");
        }
        if (saleScope == SaleScope.ASSET) {
            if (!List.of("待出售", "已闲置", "使用中", "已出售").contains(asset.getStatus())) {
                throw new BizException(ErrorCode.SALE_STATUS_CONFLICT, "资产状态不允许售出");
            }
            // Older assets may have been marked sold without a transaction.
            // Check under the asset lock so a retry cannot create a second sale.
            if (saleMapper.findByAssetId(id).stream().anyMatch(sale -> parseSaleScope(sale) == SaleScope.ASSET)) {
                throw new BizException(ErrorCode.SALE_STATUS_CONFLICT, "已有整机出售记录，请核对后修改原记录");
            }
        }
        Map<Long, DictPlatform> platformCache = new HashMap<>();
        Sale sale = new Sale();
        sale.setAssetId(id);
        applySaleRequest(asset, request, platformCache, sale);
        saleMapper.insert(sale);
        syncAssetStatusBySales(asset);
        List<Purchase> purchases = purchaseMapper.findByAssetId(id);
        Sale saved = saleMapper.findById(sale.getId());
        DeviceAsset latestAsset = assetMapper.findById(id);
        return toSaleDTO(saved, latestAsset, purchases);
    }

    @Override
    @Transactional
    public void updateAssetStatus(Long id, String status) {
        if (!VALID_STATUSES.contains(status)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "资产状态非法");
        }
        Optional.ofNullable(assetMapper.findById(id))
                .orElseThrow(() -> new BizException(ErrorCode.ASSET_NOT_FOUND));
        assetMapper.updateStatus(id, status);
    }

    @Override
    @Transactional
    public void batchUpdateAssets(AssetBatchUpdateRequest request) {
        List<Long> ids = request.getAssetIds().stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "请选择至少一个物品");
        }
        boolean hasStatus = StringUtils.hasText(request.getStatus());
        boolean hasCategory = request.getCategoryId() != null;
        boolean hasAddTags = request.getAddTagIds() != null && !request.getAddTagIds().isEmpty();
        boolean hasRemoveTags = request.getRemoveTagIds() != null && !request.getRemoveTagIds().isEmpty();
        if (!hasStatus && !hasCategory && !hasAddTags && !hasRemoveTags) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "未提供任何批量修改内容");
        }
        if (hasStatus && !VALID_STATUSES.contains(request.getStatus())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "资产状态非法");
        }

        // 涉及分类调整时，与单条更新保持一致，先串行化前代与路线关系写入。
        if (hasCategory) {
            assetMapper.lockUpgradeRelationships();
        }
        List<DeviceAsset> assets = assetMapper.findByIds(ids);
        if (assets.size() != ids.size()) {
            throw new BizException(ErrorCode.ASSET_NOT_FOUND);
        }

        if (hasCategory) {
            Map<Long, DictCategory> categoryMap = loadCategoryMap();
            DictCategory category = resolveCategory(request.getCategoryId(), categoryMap);
            String categoryPath = buildCategoryPath(category.getId(), categoryMap);
            for (DeviceAsset asset : assets) {
                if (!Objects.equals(asset.getCategoryId(), category.getId())
                        && !assetMapper.findSuccessorsInOtherCategoriesForUpdate(asset.getId(), category.getId()).isEmpty()) {
                    throw new BizException(ErrorCode.VALIDATION_ERROR,
                            "物品「" + asset.getName() + "」已被关联为上代产品，请先解除关联再修改分类");
                }
            }
            for (DeviceAsset asset : assets) {
                assetMapper.updateCategory(asset.getId(), category.getId(), categoryPath);
            }
        }

        if (hasStatus) {
            assetMapper.batchUpdateStatus(ids, request.getStatus());
        }

        if (hasAddTags) {
            List<Long> addTagIds = validateTagIds(request.getAddTagIds());
            for (Long assetId : ids) {
                Set<Long> existing = new HashSet<>(assetTagMapMapper.findTagIdsByAssetId(assetId));
                List<AssetTagMap> toInsert = addTagIds.stream()
                        .filter(tagId -> !existing.contains(tagId))
                        .map(tagId -> {
                            AssetTagMap map = new AssetTagMap();
                            map.setAssetId(assetId);
                            map.setTagId(tagId);
                            return map;
                        })
                        .toList();
                if (!toInsert.isEmpty()) {
                    assetTagMapMapper.batchInsert(toInsert);
                }
            }
        }

        if (hasRemoveTags) {
            List<Long> removeTagIds = validateTagIds(request.getRemoveTagIds());
            if (!removeTagIds.isEmpty()) {
                for (Long assetId : ids) {
                    assetTagMapMapper.deleteByAssetIdAndTagIds(assetId, removeTagIds);
                }
            }
        }
    }

    @Override
    @Transactional
    public SaleDTO updateSale(Long assetId, Long saleId, AssetSellRequest request) {
        DeviceAsset asset = Optional.ofNullable(assetMapper.findByIdForUpdate(assetId))
                .orElseThrow(() -> new BizException(ErrorCode.ASSET_NOT_FOUND));
        Sale existing = Optional.ofNullable(saleMapper.findById(saleId))
                .orElseThrow(() -> new BizException(ErrorCode.SALE_NOT_FOUND));
        if (!Objects.equals(existing.getAssetId(), assetId)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "售出记录不属于当前资产");
        }
        SaleScope saleScope = Optional.ofNullable(request.getSaleScope()).orElse(SaleScope.ASSET);
        List<String> allowedStatuses = List.of("待出售", "已闲置", "使用中", "已出售");
        if (saleScope == SaleScope.ASSET && !allowedStatuses.contains(asset.getStatus())) {
            throw new BizException(ErrorCode.SALE_STATUS_CONFLICT, "当前状态不可编辑为整机售出");
        }
        LocalDate purchaseDate = Optional.ofNullable(asset.getPurchaseDate()).orElse(request.getSaleDate());
        if (saleScope == SaleScope.ASSET && request.getSaleDate().isBefore(purchaseDate)) {
            throw new BizException(ErrorCode.DATE_RANGE_CONFLICT, "售出日期不能早于购买日期");
        }
        Map<Long, DictPlatform> platformCache = new HashMap<>();
        applySaleRequest(asset, request, platformCache, existing);
        existing.setId(saleId);
        saleMapper.update(existing);
        syncAssetStatusBySales(asset);
        List<Purchase> purchases = purchaseMapper.findByAssetId(assetId);
        Sale saved = saleMapper.findById(saleId);
        DeviceAsset latestAsset = assetMapper.findById(assetId);
        return toSaleDTO(saved, latestAsset, purchases);
    }

    @Override
    @Transactional
    public void deleteSale(Long assetId, Long saleId) {
        DeviceAsset asset = Optional.ofNullable(assetMapper.findByIdForUpdate(assetId))
                .orElseThrow(() -> new BizException(ErrorCode.ASSET_NOT_FOUND));
        Sale existing = Optional.ofNullable(saleMapper.findById(saleId))
                .orElseThrow(() -> new BizException(ErrorCode.SALE_NOT_FOUND));
        if (!Objects.equals(existing.getAssetId(), assetId)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "售出记录不属于当前资产");
        }
        saleMapper.deleteById(saleId);
        syncAssetStatusBySales(asset);
    }

        private void validateDates(AssetCreateRequest request) {
        LocalDate purchaseDate = request.getPurchaseDate();
        if (purchaseDate != null && request.getRetiredDate() != null
                && request.getRetiredDate().isBefore(purchaseDate)) {
            throw new BizException(ErrorCode.DATE_RANGE_CONFLICT, "报废日期不能早于购买日期");
        }
        // 配件可能早于主物品购买，因此不再限制采购记录日期必须晚于主物品购买日期。
    }

private DeviceAsset buildDeviceAsset(AssetCreateRequest request, DictCategory category, String categoryPath, DictBrand brand) {
        if (!VALID_STATUSES.contains(request.getStatus())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "资产状态非法");
        }
        DeviceAsset asset = new DeviceAsset();
        asset.setName(request.getName());
        asset.setCategoryId(category != null ? category.getId() : null);
        asset.setCategoryPath(categoryPath);
        asset.setBrandId(brand != null ? brand.getId() : null);
        asset.setBrand(determineBrandName(request.getBrand(), brand));
        asset.setModel(request.getModel());
        asset.setSerialNo(request.getSerialNo());
        asset.setSpecifications(resolveSpecifications(request));
        asset.setPredecessorAssetId(request.getPredecessorAssetId());
        asset.setStatus(request.getStatus());
        asset.setPurchaseDate(request.getPurchaseDate());
        // 历史库仍保留 enabled_date 的 NOT NULL 约束；新建物品以购买日作为启用日。
        asset.setEnabledDate(request.getPurchaseDate());
        asset.setRetiredDate(request.getRetiredDate());
        asset.setCoverImageUrl(storagePathHelper.toStoredReference(request.getCoverImageUrl()));
        applyGallery(asset, request.getImageUrls());
        asset.setRelatedLinks(toJsonRelatedLinks(request.getRelatedLinks()));
        asset.setManualUseMonths(request.getManualUseMonths());
        asset.setNotes(request.getNotes());
        return asset;
    }

    /** 优先采用结构化 specItems 并格式化为规范多行文本；未传 specItems 时原样兼容旧版 specifications 文本。 */
    private void applyGallery(DeviceAsset asset, List<String> imageUrls) {
        if (imageUrls == null) return;
        List<String> images = imageUrls.stream().map(storagePathHelper::toStoredReference)
                .filter(Objects::nonNull).distinct().toList();
        String cover = asset.getCoverImageUrl();
        if (cover != null && !images.contains(cover)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "封面必须选自物品图片");
        }
        if (cover == null && !images.isEmpty()) {
            cover = images.get(0);
        }
        asset.setCoverImageUrl(cover);
        String selectedCover = cover;
        try {
            asset.setGalleryImages(objectMapper.writeValueAsString(images.stream()
                    .filter(image -> !image.equals(selectedCover)).toList()));
        } catch (JsonProcessingException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "物品图片保存失败");
        }
    }

    private List<String> galleryUrls(DeviceAsset asset) {
        List<String> images = new ArrayList<>();
        if (asset.getCoverImageUrl() != null) images.add(asset.getCoverImageUrl());
        if (asset.getGalleryImages() != null) {
            try {
                images.addAll(objectMapper.readValue(asset.getGalleryImages(),
                        objectMapper.getTypeFactory().constructCollectionType(List.class, String.class)));
            } catch (JsonProcessingException e) {
                throw new BizException(ErrorCode.INTERNAL_ERROR, "物品图片读取失败");
            }
        }
        return storagePathHelper.toBrowserUrls(images).stream().distinct().toList();
    }

    private String resolveSpecifications(AssetCreateRequest request) {
        if (request.isSpecItemsSpecified()) {
            if (request.getSpecItems() != null) {
                return AssetSpecificationCodec.format(request.getSpecItems());
            }
            return request.getSpecifications();
        }
        return request.getSpecifications();
    }

    private void persistPurchases(Long assetId, List<PurchaseRequest> purchaseRequests, Map<Long, DictPlatform> platformCache) {
        if (purchaseRequests == null || purchaseRequests.isEmpty()) {
            return;
        }
        for (PurchaseRequest request : purchaseRequests) {
            purchaseMapper.insert(buildPurchase(assetId, request, platformCache));
        }
    }

    private void syncPurchases(Long assetId, List<PurchaseRequest> requests, Map<Long, DictPlatform> platformCache) {
        if (requests == null) return;
        Map<Long, Purchase> existing = purchaseMapper.findByAssetId(assetId).stream()
                .collect(Collectors.toMap(Purchase::getId, purchase -> purchase));
        Set<Long> retained = new HashSet<>();
        for (PurchaseRequest request : requests) {
            if (request.getId() == null) {
                purchaseMapper.insert(buildPurchase(assetId, request, platformCache));
                continue;
            }
            Purchase old = existing.get(request.getId());
            if (old == null || !retained.add(request.getId())) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "购买记录不存在、重复或不属于当前物品");
            }
            if (samePurchase(old, request)) continue;
            Purchase updated = buildPurchase(assetId, request, platformCache);
            updated.setId(old.getId());
            purchaseMapper.update(updated);
        }
        for (Purchase old : existing.values()) {
            if (!retained.contains(old.getId())) purchaseMapper.delete(old.getId());
        }
    }

    private boolean samePurchase(Purchase old, PurchaseRequest request) {
        Long effectiveBrandId = "PRIMARY".equals(request.getType()) ? null : request.getBrandId();
        return Objects.equals(old.getType(), request.getType())
                && Objects.equals(old.getName(), request.getName())
                && Objects.equals(old.getBrandId(), effectiveBrandId)
                && Objects.equals(old.getPlatformId(), request.getPlatformId())
                && Objects.equals(old.getSeller(), request.getSeller())
                && sameAmount(old.getPrice(), request.getPrice())
                && sameAmount(old.getShippingCost(), request.getShippingCost())
                && Objects.equals(old.getQuantity(), Optional.ofNullable(request.getQuantity()).orElse(1))
                && Objects.equals(old.getPurchaseDate(), request.getPurchaseDate())
                && ("ACCESSORY".equals(request.getType()) ||
                    (Objects.equals(old.getWarrantyMonths(), request.getWarrantyMonths())
                     && Objects.equals(old.getWarrantyExpireDate(), request.getWarrantyExpireDate())))
                && Objects.equals(old.getProductLink(), request.getProductLink())
                && Objects.equals(old.getAttachments(), toJson(request.getAttachments()))
                && Objects.equals(old.getNotes(), request.getNotes());
    }

    private boolean sameAmount(BigDecimal left, BigDecimal right) {
        return defaultZero(left).compareTo(defaultZero(right)) == 0;
    }

    private Purchase buildPurchase(Long assetId, PurchaseRequest request, Map<Long, DictPlatform> platformCache) {
        validatePurchaseName(request);
        validatePurchase(request);
        Purchase purchase = new Purchase();
        purchase.setAssetId(assetId);
        purchase.setType(request.getType());
        purchase.setName(request.getName());
        if (!"PRIMARY".equals(request.getType())) {
            DictBrand brand = resolveBrand(request.getBrandId());
            if (brand != null) {
                purchase.setBrandId(brand.getId());
                purchase.setBrandName(brand.getName());
            }
        }
        DictPlatform platform = resolvePlatform(request.getPlatformId(), platformCache);
        if (platform != null) {
            purchase.setPlatformId(platform.getId());
            purchase.setPlatformName(platform.getName());
        }
        purchase.setSeller(request.getSeller());
        purchase.setPrice(request.getPrice());
        purchase.setCurrency("CNY");
        purchase.setQuantity(Optional.ofNullable(request.getQuantity()).orElse(1));
        purchase.setShippingCost(defaultZero(request.getShippingCost()));
        purchase.setPurchaseDate(request.getPurchaseDate());
        purchase.setInvoiceNo("");
        purchase.setWarrantyMonths("ACCESSORY".equals(request.getType()) ? null : request.getWarrantyMonths());
        purchase.setWarrantyExpireDate("ACCESSORY".equals(request.getType()) ? null : request.getWarrantyExpireDate());
        purchase.setProductLink(request.getProductLink());
        purchase.setAttachments(toJson(request.getAttachments()));
        purchase.setNotes(request.getNotes());
        return purchase;
    }

    private void refreshPrimaryPurchase(Long assetId) {
        List<Purchase> purchases = purchaseMapper.findByAssetId(assetId);
        if (purchases.isEmpty()) {
            assetMapper.updatePrimaryInfo(assetId, null, null);
            return;
        }
        Purchase primary = purchases.stream()
                .filter(p -> Objects.equals("PRIMARY", p.getType()))
                .min(Comparator.comparing(Purchase::getPurchaseDate, Comparator.nullsLast(Comparator.naturalOrder())))
                .orElse(purchases.get(0));
        assetMapper.updatePrimaryInfo(assetId, primary.getId(), primary.getPurchaseDate());
    }

    private Map<Long, List<AssetPriceHistory>> loadPriceHistoriesByAsset(List<DeviceAsset> assets) {
        if (assetPriceHistoryMapper == null || assets == null || assets.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> ids = assets.stream()
                .map(DeviceAsset::getId)
                .filter(Objects::nonNull)
                .toList();
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        List<AssetPriceHistory> records = Optional.ofNullable(assetPriceHistoryMapper.findByAssetIds(ids))
                .orElse(List.of());
        return records.stream().collect(Collectors.groupingBy(AssetPriceHistory::getAssetId));
    }

    private AssetSummaryDTO buildSummary(DeviceAsset asset, List<Purchase> purchases, List<Sale> sales,
                                         List<TagDTO> tags, List<AssetPriceHistory> priceHistories) {
        AssetMetrics metrics = calculateMetrics(asset, purchases, sales);
        Purchase primary = primaryPurchase(purchases);
        BigDecimal primaryPrice = primary == null ? null : primary.getPrice();
        AssetPriceHistory latestHistory = (priceHistories == null || priceHistories.isEmpty())
                ? null
                : priceHistories.get(priceHistories.size() - 1);
        BigDecimal latestPrice = latestHistory == null ? null : latestHistory.getPrice();
        LocalDate latestDate = latestHistory == null ? null : latestHistory.getObservedDate();
        BigDecimal changeRate = (primaryPrice != null && latestPrice != null)
                ? AssetPriceHistoryServiceImpl.calculateRate(latestPrice.subtract(primaryPrice), primaryPrice)
                : null;
        return new AssetSummaryDTO(
                asset.getId(),
                asset.getName(),
                asset.getCategoryId(),
                asset.getCategoryPath(),
                asset.getStatus(),
                storagePathHelper.toBrowserUrl(asset.getCoverImageUrl()),
                metrics.totalInvest,
                metrics.avgCostPerDay,
                metrics.useDays,
                metrics.lastNetIncome,
                asset.getPurchaseDate(),
                tags,
                primaryPrice,
                latestPrice,
                latestDate,
                changeRate,
                priceHistories == null ? 0 : priceHistories.size()
        );
    }

    private BrandDTO toBrandDTO(DictBrand brand, String fallbackName) {
        if (brand == null) {
            if (fallbackName == null || fallbackName.isBlank()) {
                return null;
            }
            return new BrandDTO(null, fallbackName, null, null, null, null);
        }
        return new BrandDTO(
                brand.getId(),
                brand.getName(),
                brand.getAlias(),
                brand.getInitial(),
                DictIconHelper.toDisplayValue(brand.getIcon(), storagePathHelper),
                brand.getSort()
        );
    }

    private AssetMetrics calculateMetrics(DeviceAsset asset, List<Purchase> purchases, List<Sale> sales) {
        BigDecimal totalInvest = calculateTotalInvest(purchases);
        long useDays = calculateUseDays(asset, sales);
        BigDecimal avgCost = useDays == 0 ? BigDecimal.ZERO : totalInvest
                .divide(BigDecimal.valueOf(useDays), 2, RoundingMode.HALF_UP);
        Sale latestSale = sales.stream().max(Comparator.comparing(Sale::getSaleDate)).orElse(null);
        BigDecimal netIncome = latestSale != null ? Optional.ofNullable(latestSale.getNetIncome()).orElse(BigDecimal.ZERO) : BigDecimal.ZERO;
        return new AssetMetrics(totalInvest.setScale(2, RoundingMode.HALF_UP), useDays, avgCost, netIncome);
    }

    private long calculateUseDays(DeviceAsset asset, List<Sale> sales) {
        LocalDate start = resolveUsageStart(asset);
        LocalDate end = resolveUsageEnd(asset, sales);
        long days = ChronoUnit.DAYS.between(start, end);
        return Math.max(days, 1);
    }

    private LocalDate resolveUsageStart(DeviceAsset asset) {
        return Optional.ofNullable(asset.getPurchaseDate()).orElse(LocalDate.now());
    }

    private LocalDate resolveUsageEnd(DeviceAsset asset, List<Sale> sales) {
        Optional<LocalDate> latestSale = latestAssetSaleDate(sales);
        if (latestSale.isPresent()) {
            return latestSale.get();
        }
        if ("已出售".equals(asset.getStatus())) {
            return Optional.ofNullable(asset.getRetiredDate()).orElse(LocalDate.now());
        }
        if ("已丢弃".equals(asset.getStatus())) {
            return Optional.ofNullable(asset.getRetiredDate()).orElse(LocalDate.now());
        }
        return LocalDate.now();
    }

    private Optional<LocalDate> latestAssetSaleDate(List<Sale> sales) {
        if (sales == null || sales.isEmpty()) {
            return Optional.empty();
        }
        return sales.stream()
                .filter(sale -> SaleScope.ASSET.name().equalsIgnoreCase(sale.getSaleScope()))
                .max(Comparator.comparing(Sale::getSaleDate, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(Sale::getSaleDate);
    }

    /**
     * 计算单条售出记录的使用天数，优先以配件自身购买日期为起点。
     */
    private long calculateUseDaysForSale(DeviceAsset asset, Sale sale, List<Purchase> purchases) {
        LocalDate start = resolveSaleUsageStart(asset, sale, purchases);
        LocalDate saleDate = Optional.ofNullable(sale.getSaleDate()).orElse(LocalDate.now());
        long days = ChronoUnit.DAYS.between(start, saleDate);
        return Math.max(days, 1);
    }

    /**
     * 推导售出记录的起始使用日期。
     */
    private LocalDate resolveSaleUsageStart(DeviceAsset asset, Sale sale, List<Purchase> purchases) {
        SaleScope saleScope = parseSaleScope(sale);
        if (saleScope == SaleScope.ACCESSORY && sale.getPurchaseId() != null) {
            return purchases.stream()
                    .filter(purchase -> Objects.equals(purchase.getId(), sale.getPurchaseId()))
                    .map(Purchase::getPurchaseDate)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElseGet(() -> resolveUsageStart(asset));
        }
        return resolveUsageStart(asset);
    }

    private BigDecimal calculateTotalInvest(List<Purchase> purchases) {
        if (purchases == null || purchases.isEmpty()) {
            return BigDecimal.ZERO;
        }
        return purchases.stream()
                .map(this::calculatePurchaseCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal calculatePurchaseCost(Purchase purchase) {
        if (purchase == null) {
            return BigDecimal.ZERO;
        }
        return defaultZero(purchase.getPrice()).add(defaultZero(purchase.getShippingCost()));
    }

    private BigDecimal resolveSaleCost(Sale sale, List<Purchase> purchases) {
        if (purchases == null || purchases.isEmpty()) {
            return BigDecimal.ZERO;
        }
        if (sale.getPurchaseId() != null) {
            return purchases.stream()
                    .filter(p -> Objects.equals(p.getId(), sale.getPurchaseId()))
                    .findFirst()
                    .map(this::calculatePurchaseCost)
                    .orElse(BigDecimal.ZERO);
        }
        SaleScope saleScope = parseSaleScope(sale);
        if (saleScope == SaleScope.ACCESSORY) {
            return BigDecimal.ZERO;
        }
        return purchases.stream()
                .filter(p -> "PRIMARY".equalsIgnoreCase(p.getType()))
                .map(this::calculatePurchaseCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private SaleScope parseSaleScope(Sale sale) {
        return Optional.ofNullable(sale.getSaleScope())
                .map(scope -> {
                    try {
                        return SaleScope.valueOf(scope);
                    } catch (IllegalArgumentException ex) {
                        return SaleScope.ASSET;
                    }
                })
                .orElse(SaleScope.ASSET);
    }

    private void applySaleRequest(DeviceAsset asset, AssetSellRequest request,
                                  Map<Long, DictPlatform> platformCache, Sale sale) {
        SaleScope saleScope = Optional.ofNullable(request.getSaleScope()).orElse(SaleScope.ASSET);
        sale.setSaleScope(saleScope.name());
        if (saleScope == SaleScope.ACCESSORY) {
            Long purchaseId = request.getPurchaseId();
            if (purchaseId == null) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "配件出售需要选择购买记录");
            }
            Purchase purchase = Optional.ofNullable(purchaseMapper.findById(purchaseId))
                    .orElseThrow(() -> new BizException(ErrorCode.PURCHASE_NOT_FOUND));
            if (!Objects.equals(purchase.getAssetId(), asset.getId())) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "购买记录不属于该资产");
            }
            if (!"ACCESSORY".equalsIgnoreCase(purchase.getType())) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "仅支持出售配件类型的购买记录");
            }
            if (purchase.getPurchaseDate() != null && request.getSaleDate() != null
                    && request.getSaleDate().isBefore(purchase.getPurchaseDate())) {
                throw new BizException(ErrorCode.DATE_RANGE_CONFLICT, "售出日期不能早于配件购买日期");
            }
            validateAccessorySaleUniqueness(purchase.getId(), sale.getId());
            sale.setPurchaseId(purchase.getId());
        } else {
            sale.setPurchaseId(null);
        }
        DictPlatform salePlatform = resolvePlatform(request.getPlatformId(), platformCache);
        if (salePlatform != null) {
            sale.setPlatformId(salePlatform.getId());
            sale.setPlatformName(salePlatform.getName());
        } else {
            sale.setPlatformId(null);
            sale.setPlatformName(null);
        }
        sale.setBuyer(request.getBuyer());
        sale.setSalePrice(request.getSalePrice());
        sale.setFee(defaultZero(request.getFee()));
        sale.setShippingCost(defaultZero(request.getShippingCost()));
        sale.setOtherCost(defaultZero(request.getOtherCost()));
        sale.setNetIncome(request.getSalePrice()
                .subtract(defaultZero(request.getFee()))
                .subtract(defaultZero(request.getShippingCost()))
                .subtract(defaultZero(request.getOtherCost())));
        sale.setSaleDate(request.getSaleDate());
        sale.setAttachments(toJson(request.getAttachments()));
        sale.setNotes(request.getNotes());
    }

    private void syncAssetStatusBySales(DeviceAsset asset) {
        List<Sale> sales = saleMapper.findByAssetId(asset.getId());
        Optional<LocalDate> latestSale = latestAssetSaleDate(sales);
        if (latestSale.isPresent()) {
            assetMapper.updateStatusAndRetiredDate(asset.getId(), "已出售", latestSale.get());
            return;
        }
        if ("已出售".equals(asset.getStatus())) {
            assetMapper.updateStatusAndRetiredDate(asset.getId(), "使用中", null);
        }
    }

    private List<String> parseStringList(String jsonArray) {
        if (jsonArray == null || jsonArray.isBlank()) {
            return Collections.emptyList();
        }
        try {
            List<String> values = objectMapper.readValue(jsonArray,
                    objectMapper.getTypeFactory().constructCollectionType(List.class, String.class));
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
            throw new BizException(ErrorCode.INTERNAL_ERROR, "JSON 序列化失败");
        }
    }

    private List<AssetRelatedLinkDTO> parseRelatedLinks(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, objectMapper.getTypeFactory()
                    .constructCollectionType(List.class, AssetRelatedLinkDTO.class));
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    private String toJsonRelatedLinks(List<AssetRelatedLinkRequest> links) {
        if (links == null || links.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(links);
        } catch (JsonProcessingException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "相关链接序列化失败");
        }
    }

    private PurchaseDTO toPurchaseDTO(Purchase purchase) {
        return new PurchaseDTO(
                purchase.getId(),
                purchase.getType(),
                purchase.getName(),
                purchase.getBrandId(),
                purchase.getBrandName(),
                purchase.getPlatformId(),
                purchase.getPlatformName(),
                purchase.getSeller(),
                purchase.getPrice(),
                purchase.getShippingCost(),
                purchase.getQuantity(),
                purchase.getPurchaseDate(),
                purchase.getWarrantyMonths(),
                purchase.getWarrantyExpireDate(),
                purchase.getProductLink(),
                storagePathHelper.toBrowserUrls(parseStringList(purchase.getAttachments())),
                purchase.getNotes()
        );
    }

    private SaleDTO toSaleDTO(Sale sale, DeviceAsset asset, List<Purchase> purchases) {
        if (sale == null) {
            return null;
        }
        SaleScope saleScope = parseSaleScope(sale);
        long useDays = calculateUseDaysForSale(asset, sale, purchases);
        BigDecimal salePrice = Optional.ofNullable(sale.getSalePrice()).orElse(BigDecimal.ZERO);
        BigDecimal lossAmount = resolveSaleCost(sale, purchases)
                .subtract(salePrice)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal dailyUsageCost = useDays == 0
                ? BigDecimal.ZERO
                : lossAmount.divide(BigDecimal.valueOf(useDays), 2, RoundingMode.HALF_UP);
        BigDecimal monthlyUsageCost = useDays == 0
                ? BigDecimal.ZERO
                : lossAmount.multiply(BigDecimal.valueOf(30))
                .divide(BigDecimal.valueOf(useDays), 2, RoundingMode.HALF_UP);
        return new SaleDTO(
                sale.getId(),
                saleScope,
                sale.getPurchaseId(),
                sale.getPlatformId(),
                sale.getPlatformName(),
                sale.getBuyer(),
                sale.getSalePrice(),
                sale.getFee(),
                sale.getShippingCost(),
                sale.getOtherCost(),
                sale.getNetIncome(),
                sale.getSaleDate(),
                useDays,
                lossAmount,
                dailyUsageCost,
                monthlyUsageCost,
                storagePathHelper.toBrowserUrls(parseStringList(sale.getAttachments())),
                sale.getNotes()
        );
    }

    private Map<Long, DictCategory> loadCategoryMap() {
        return dictCategoryMapper.findAll().stream()
                .collect(Collectors.toMap(DictCategory::getId, category -> category));
    }

    private DictCategory resolveCategory(Long categoryId, Map<Long, DictCategory> categoryMap) {
        if (categoryId == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "类别不能为空");
        }
        DictCategory category = categoryMap.get(categoryId);
        if (category == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "类别不存在");
        }
        return category;
    }

    private String determineBrandName(String customName, DictBrand brand) {
        if (StringUtils.hasText(customName)) {
            return customName.trim();
        }
        if (brand == null) {
            return null;
        }
        if (StringUtils.hasText(brand.getAlias())) {
            return brand.getAlias().trim();
        }
        return brand.getName();
    }

    private String buildCategoryPath(Long categoryId, Map<Long, DictCategory> categoryMap) {
        List<Long> path = new ArrayList<>();
        Set<Long> visited = new HashSet<>();
        DictCategory current = categoryMap.get(categoryId);
        while (current != null) {
            if (!visited.add(current.getId())) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "类别层级存在循环");
            }
            path.add(current.getId());
            Long parentId = current.getParentId();
            if (parentId == null) {
                break;
            }
            current = categoryMap.get(parentId);
            if (current == null) {
                current = Optional.ofNullable(dictCategoryMapper.findById(parentId))
                        .orElseThrow(() -> new BizException(ErrorCode.VALIDATION_ERROR, "类别层级不完整"));
                categoryMap.put(current.getId(), current);
            }
        }
        Collections.reverse(path);
        return path.stream().map(String::valueOf).collect(Collectors.joining("/", "/", ""));
    }

    private List<Long> validateTagIds(List<Long> tagIds) {
        if (tagIds == null || tagIds.isEmpty()) {
            return List.of();
        }
        List<Long> distinct = tagIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (distinct.isEmpty()) {
            return List.of();
        }
        List<DictTag> tags = dictTagMapper.findByIds(distinct);
        if (tags.size() != distinct.size()) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "存在无效的标签ID");
        }
        return distinct;
    }

    private void persistTags(Long assetId, List<Long> tagIds) {
        assetTagMapMapper.deleteByAssetId(assetId);
        if (tagIds == null || tagIds.isEmpty()) {
            return;
        }
        List<AssetTagMap> mappings = tagIds.stream()
                .map(tagId -> {
                    AssetTagMap map = new AssetTagMap();
                    map.setAssetId(assetId);
                    map.setTagId(tagId);
                    return map;
                })
                .toList();
        assetTagMapMapper.batchInsert(mappings);
    }

    private void validatePurchase(PurchaseRequest request) {
        if (request == null) {
            return;
        }
        String type = request.getType();
        if (type == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "购买类型不能为空");
        }
        if (List.of("ACCESSORY", "SERVICE").contains(type)
                && (request.getName() == null || request.getName().isBlank())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "配件/服务名称不能为空");
        }
    }

    private DictPlatform resolvePlatform(Long platformId, Map<Long, DictPlatform> platformCache) {
        if (platformId == null) {
            return null;
        }
        return platformCache.computeIfAbsent(platformId, id -> Optional.ofNullable(dictPlatformMapper.findById(id))
                .orElseThrow(() -> new BizException(ErrorCode.VALIDATION_ERROR, "平台不存在")));
    }

    private DictBrand resolveBrand(Long brandId) {
        if (brandId == null) {
            return null;
        }
        return Optional.ofNullable(dictBrandMapper.findById(brandId))
                .orElseThrow(() -> new BizException(ErrorCode.VALIDATION_ERROR, "品牌不存在"));
    }

    private void validatePurchaseName(PurchaseRequest request) {
        if (request == null) {
            return;
        }
        String type = request.getType();
        if (type == null) {
            return;
        }
        if (List.of("ACCESSORY", "SERVICE").contains(type) && (request.getName() == null || request.getName().isBlank())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "配件/服务名称必填");
        }
    }

    private String buildCategoryLikePattern(Long categoryId, boolean includeDescendants) {
        if (categoryId == null) {
            return null;
        }
        if (includeDescendants) {
            return "%/" + categoryId + "/%";
        }
        return "%/" + categoryId;
    }

    private List<TagDTO> toTagDTOs(List<DictTag> tags) {
        if (tags == null || tags.isEmpty()) {
            return List.of();
        }
        return tags.stream()
                .map(tag -> new TagDTO(tag.getId(), tag.getName(), tag.getColor(), tag.getIcon()))
                .toList();
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /**
     * 校验同一配件是否已有售出记录，防止重复出售。
     */
    private void validateAccessorySaleUniqueness(Long purchaseId, Long currentSaleId) {
        if (purchaseId == null) {
            return;
        }
        Sale existing = saleMapper.findByPurchaseId(purchaseId);
        if (existing != null && !Objects.equals(existing.getId(), currentSaleId)) {
            throw new BizException(ErrorCode.SALE_STATUS_CONFLICT, "该配件已售出，无法重复出售");
        }
    }

    /**
     * 内部指标封装
     */
    private record AssetMetrics(BigDecimal totalInvest, long useDays, BigDecimal avgCostPerDay,
                                BigDecimal lastNetIncome) {
    }
}

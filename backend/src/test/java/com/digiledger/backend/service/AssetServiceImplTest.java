package com.digiledger.backend.service;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.config.StorageProperties;
import com.digiledger.backend.mapper.*;
import com.digiledger.backend.model.dto.asset.AssetBatchUpdateRequest;
import com.digiledger.backend.model.dto.asset.AssetCreateRequest;
import com.digiledger.backend.model.dto.asset.AssetDetailDTO;
import com.digiledger.backend.model.dto.asset.AssetSellRequest;
import com.digiledger.backend.model.dto.asset.AssetSpecItemDTO;
import com.digiledger.backend.model.dto.asset.PurchaseRequest;
import com.digiledger.backend.model.dto.asset.SaleDTO;
import com.digiledger.backend.model.dto.upgrade.AssetUpgradeContext;
import com.digiledger.backend.model.entity.Sale;
import com.digiledger.backend.model.entity.AssetTagMap;
import com.digiledger.backend.model.entity.DeviceAsset;
import com.digiledger.backend.model.entity.DictCategory;
import com.digiledger.backend.model.entity.DictTag;
import com.digiledger.backend.model.entity.Purchase;
import com.digiledger.backend.model.enums.SaleScope;
import com.digiledger.backend.service.impl.AssetServiceImpl;
import com.digiledger.backend.util.StoragePathHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AssetServiceImplTest {

    @Test
    void backfillsMissingWholeSaleOnceEvenIfAnAccessoryWasSold() {
        var assets = mock(AssetMapper.class);
        var sales = mock(SaleMapper.class);
        var service = service(assets, mock(PurchaseMapper.class), sales);
        var asset = new DeviceAsset();
        asset.setId(42L);
        asset.setStatus("已出售");
        asset.setPurchaseDate(LocalDate.of(2022, 5, 1));
        when(assets.findByIdForUpdate(42L)).thenReturn(asset);
        when(assets.findById(42L)).thenReturn(asset);
        var accessory = new Sale();
        accessory.setSaleScope("ACCESSORY");
        var history = new java.util.ArrayList<Sale>();
        history.add(accessory);
        when(sales.findByAssetId(42L)).thenReturn(history);
        when(sales.insert(any())).thenAnswer(invocation -> {
            Sale sale = invocation.getArgument(0);
            sale.setId(7L);
            history.add(sale);
            return 1;
        });
        when(sales.findById(7L)).thenAnswer(invocation -> history.get(1));
        var request = new AssetSellRequest();
        request.setSalePrice(new BigDecimal("888"));
        request.setFee(new BigDecimal("8"));
        request.setSaleDate(LocalDate.of(2023, 5, 1));
        assertEquals(new BigDecimal("880"), service.sellAsset(42L, request).netIncome());
        verify(assets).updateStatusAndRetiredDate(42L, "已出售", request.getSaleDate());
        assertThrows(BizException.class, () -> service.sellAsset(42L, request));
        verify(sales).insert(any());
    }

    @Test
    void deletesAssetAndItsOnlyPrimaryPurchase() {
        AssetMapper assets = mock(AssetMapper.class);
        PurchaseMapper purchases = mock(PurchaseMapper.class);
        SaleMapper sales = mock(SaleMapper.class);
        DeviceAsset asset = new DeviceAsset();
        asset.setId(1L);
        Purchase primary = new Purchase();
        primary.setId(2L);
        primary.setType("PRIMARY");
        when(assets.findById(1L)).thenReturn(asset);
        when(purchases.findByAssetId(1L)).thenReturn(List.of(primary));
        when(sales.countByAsset(1L)).thenReturn(0);

        service(assets, purchases, sales).deleteAsset(1L);

        verify(purchases).delete(2L);
        verify(assets).delete(1L);
    }

    @Test
    void keepsDeletionBlockedWhenAdditionalPurchaseRecordsExist() {
        AssetMapper assets = mock(AssetMapper.class);
        PurchaseMapper purchases = mock(PurchaseMapper.class);
        SaleMapper sales = mock(SaleMapper.class);
        DeviceAsset asset = new DeviceAsset();
        asset.setId(1L);
        Purchase primary = new Purchase();
        primary.setType("PRIMARY");
        Purchase accessory = new Purchase();
        accessory.setType("ACCESSORY");
        when(assets.findById(1L)).thenReturn(asset);
        when(purchases.findByAssetId(1L)).thenReturn(List.of(primary, accessory));
        when(sales.countByAsset(1L)).thenReturn(0);

        assertThrows(BizException.class, () -> service(assets, purchases, sales).deleteAsset(1L));

        verify(purchases, never()).delete(anyLong());
        verify(assets, never()).delete(anyLong());
    }

    @Test
    void specificationsFlowThroughUpdateAndDetail() {
        AssetMapper assets = mock(AssetMapper.class);
        PurchaseMapper purchases = mock(PurchaseMapper.class);
        SaleMapper sales = mock(SaleMapper.class);
        DictCategoryMapper categories = mock(DictCategoryMapper.class);
        DictCategory category = new DictCategory(); category.setId(3L); category.setName("手机");
        when(categories.findAll()).thenReturn(List.of(category));
        DeviceAsset existing = new DeviceAsset(); existing.setId(1L); existing.setCategoryId(3L);
        when(assets.findById(1L)).thenReturn(existing);
        when(purchases.findByAssetId(1L)).thenReturn(List.of());
        when(sales.findByAssetId(1L)).thenReturn(List.of());
        AssetCreateRequest request = new AssetCreateRequest();
        request.setName("手机"); request.setCategoryId(3L); request.setStatus("使用中");
        request.setSpecifications("CPU A\n内存 16GB");
        var service = service(assets, purchases, sales, categories);
        service.updateAsset(1L, request);
        ArgumentCaptor<DeviceAsset> saved = ArgumentCaptor.forClass(DeviceAsset.class);
        verify(assets).update(saved.capture());
        assertEquals("CPU A\n内存 16GB", saved.getValue().getSpecifications());

        existing.setSpecifications(saved.getValue().getSpecifications());
        assertEquals("CPU A\n内存 16GB", service.getAssetDetail(1L).specifications());

        request.setSpecifications("");
        service.updateAsset(1L, request);
        verify(assets, times(2)).update(saved.capture());
        assertEquals("", saved.getValue().getSpecifications());

        // 结构化 specItems 优先写入并双向解析
        AssetCreateRequest structured = new AssetCreateRequest();
        structured.setName("手机"); structured.setCategoryId(3L); structured.setStatus("使用中");
        structured.setSpecItems(List.of(
                new AssetSpecItemDTO("处理器", "骁龙 W5 Gen 1"),
                new AssetSpecItemDTO("屏幕", "1.54 英寸 LTPO AMOLED")
        ));
        service.updateAsset(1L, structured);
        verify(assets, times(3)).update(saved.capture());
        assertEquals("处理器：骁龙 W5 Gen 1\n屏幕：1.54 英寸 LTPO AMOLED", saved.getValue().getSpecifications());

        existing.setSpecifications(saved.getValue().getSpecifications());
        AssetDetailDTO detail = service.getAssetDetail(1L);
        assertEquals(2, detail.specItems().size());
        assertEquals("处理器", detail.specItems().get(0).getLabel());
        assertEquals("骁龙 W5 Gen 1", detail.specItems().get(0).getValue());
        assertEquals("屏幕", detail.specItems().get(1).getLabel());

        // 历史纯文本段落完整保留，不丢失任何内容
        existing.setSpecifications("黑色，钛合金表体，1200mAh 电池");
        AssetDetailDTO legacyDetail = service.getAssetDetail(1L);
        assertEquals(1, legacyDetail.specItems().size());
        assertEquals("", legacyDetail.specItems().get(0).getLabel());
        assertEquals("黑色，钛合金表体，1200mAh 电池", legacyDetail.specItems().get(0).getValue());
    }

    @Test
    void editingAssetKeepsUnchangedPurchaseIdAndLegacyAccessoryWarranty() {
        AssetMapper assets = mock(AssetMapper.class);
        PurchaseMapper purchases = mock(PurchaseMapper.class);
        SaleMapper sales = mock(SaleMapper.class);
        DictCategoryMapper categories = mock(DictCategoryMapper.class);
        DictCategory category = new DictCategory(); category.setId(3L); category.setName("手机");
        when(categories.findAll()).thenReturn(List.of(category));
        DeviceAsset asset = new DeviceAsset(); asset.setId(1L); asset.setCategoryId(3L);
        when(assets.findById(1L)).thenReturn(asset);
        Purchase existing = new Purchase();
        existing.setId(9L); existing.setAssetId(1L); existing.setType("ACCESSORY");
        existing.setName("保护壳"); existing.setPrice(new BigDecimal("99.00"));
        existing.setShippingCost(BigDecimal.ZERO); existing.setQuantity(1);
        existing.setPurchaseDate(LocalDate.of(2026, 1, 1)); existing.setWarrantyMonths(12);
        when(purchases.findByAssetId(1L)).thenReturn(List.of(existing));
        PurchaseRequest record = new PurchaseRequest();
        record.setId(9L); record.setType("ACCESSORY"); record.setName("保护壳");
        record.setPrice(new BigDecimal("99")); record.setShippingCost(BigDecimal.ZERO);
        record.setQuantity(1); record.setPurchaseDate(LocalDate.of(2026, 1, 1));
        AssetCreateRequest request = new AssetCreateRequest();
        request.setName("手机新备注"); request.setCategoryId(3L); request.setStatus("使用中");
        request.setPurchases(List.of(record));

        service(assets, purchases, sales, categories).updateAsset(1L, request);

        verify(purchases, never()).delete(anyLong());
        verify(purchases, never()).update(any(Purchase.class));
        verify(purchases, never()).insert(any(Purchase.class));
    }

    @Test
    void editingAccessoryUpdatesSameIdAndClearsWarranty() {
        AssetMapper assets = mock(AssetMapper.class);
        PurchaseMapper purchases = mock(PurchaseMapper.class);
        SaleMapper sales = mock(SaleMapper.class);
        DictCategoryMapper categories = mock(DictCategoryMapper.class);
        DictCategory category = new DictCategory(); category.setId(3L); category.setName("手机");
        when(categories.findAll()).thenReturn(List.of(category));
        DeviceAsset asset = new DeviceAsset(); asset.setId(1L); asset.setCategoryId(3L);
        when(assets.findById(1L)).thenReturn(asset);
        Purchase existing = new Purchase();
        existing.setId(9L); existing.setAssetId(1L); existing.setType("ACCESSORY");
        existing.setName("保护壳"); existing.setPrice(new BigDecimal("99.00"));
        existing.setShippingCost(BigDecimal.ZERO); existing.setQuantity(1);
        existing.setPurchaseDate(LocalDate.of(2026, 1, 1)); existing.setWarrantyMonths(12);
        when(purchases.findByAssetId(1L)).thenReturn(List.of(existing));
        PurchaseRequest record = new PurchaseRequest();
        record.setId(9L); record.setType("ACCESSORY"); record.setName("新保护壳");
        record.setPrice(new BigDecimal("99")); record.setQuantity(1);
        record.setPurchaseDate(LocalDate.of(2026, 1, 1));
        AssetCreateRequest request = new AssetCreateRequest();
        request.setName("手机"); request.setCategoryId(3L); request.setStatus("使用中");
        request.setPurchases(List.of(record));

        service(assets, purchases, sales, categories).updateAsset(1L, request);

        ArgumentCaptor<Purchase> updated = ArgumentCaptor.forClass(Purchase.class);
        verify(purchases).update(updated.capture());
        assertEquals(9L, updated.getValue().getId());
        assertNull(updated.getValue().getWarrantyMonths());
        verify(purchases, never()).delete(anyLong());
    }

    @Test
    void calculatesMainSaleLossFromPrimaryPurchaseOnly() {
        AssetMapper assets = mock(AssetMapper.class);
        PurchaseMapper purchases = mock(PurchaseMapper.class);
        SaleMapper sales = mock(SaleMapper.class);
        DeviceAsset asset = new DeviceAsset();
        asset.setId(10L);
        asset.setStatus("已出售");
        asset.setPurchaseDate(LocalDate.of(2026, 9, 25));

        Purchase primary = new Purchase();
        primary.setId(101L);
        primary.setAssetId(10L);
        primary.setType("PRIMARY");
        primary.setPrice(new BigDecimal("1616.88"));
        primary.setShippingCost(BigDecimal.ZERO);
        primary.setPurchaseDate(LocalDate.of(2026, 9, 25));

        Purchase accessory = new Purchase();
        accessory.setId(102L);
        accessory.setAssetId(10L);
        accessory.setType("ACCESSORY");
        accessory.setName("3D打印钛表带");
        accessory.setPrice(new BigDecimal("399.00"));
        accessory.setShippingCost(BigDecimal.ZERO);
        accessory.setPurchaseDate(LocalDate.of(2026, 10, 1));

        Purchase serviceRecord = new Purchase();
        serviceRecord.setId(103L);
        serviceRecord.setAssetId(10L);
        serviceRecord.setType("SERVICE");
        serviceRecord.setName("延保服务");
        serviceRecord.setPrice(new BigDecimal("120.00"));
        serviceRecord.setShippingCost(BigDecimal.ZERO);
        serviceRecord.setPurchaseDate(LocalDate.of(2026, 9, 25));

        Sale mainSale = new Sale();
        mainSale.setId(201L);
        mainSale.setAssetId(10L);
        mainSale.setSaleScope("ASSET");
        mainSale.setSalePrice(new BigDecimal("695.00"));
        mainSale.setNetIncome(new BigDecimal("695.00"));
        mainSale.setSaleDate(LocalDate.of(2026, 12, 11));

        when(assets.findById(10L)).thenReturn(asset);
        when(purchases.findByAssetId(10L)).thenReturn(List.of(primary, accessory, serviceRecord));
        when(sales.findByAssetId(10L)).thenReturn(List.of(mainSale));

        SaleDTO saleDTO = service(assets, purchases, sales).getAssetDetail(10L).sales().get(0);
        assertEquals(77L, saleDTO.useDays());
        assertEquals(new BigDecimal("921.88"), saleDTO.lossAmount());
        assertEquals(new BigDecimal("11.97"), saleDTO.dailyUsageCost());
        assertEquals(new BigDecimal("359.17"), saleDTO.monthlyUsageCost());
    }

    @Test
    void sellsAccessorySeparatelyAfterMainAssetIsSold() {
        AssetMapper assets = mock(AssetMapper.class);
        PurchaseMapper purchases = mock(PurchaseMapper.class);
        SaleMapper sales = mock(SaleMapper.class);
        DeviceAsset asset = new DeviceAsset();
        asset.setId(10L);
        asset.setStatus("已出售");
        asset.setPurchaseDate(LocalDate.of(2026, 9, 25));

        Purchase primary = new Purchase();
        primary.setId(101L);
        primary.setAssetId(10L);
        primary.setType("PRIMARY");
        primary.setPrice(new BigDecimal("1616.88"));
        primary.setShippingCost(BigDecimal.ZERO);
        primary.setPurchaseDate(LocalDate.of(2026, 9, 25));

        Purchase accessory = new Purchase();
        accessory.setId(102L);
        accessory.setAssetId(10L);
        accessory.setType("ACCESSORY");
        accessory.setName("3D打印钛表带");
        accessory.setPrice(new BigDecimal("399.00"));
        accessory.setShippingCost(BigDecimal.ZERO);
        accessory.setPurchaseDate(LocalDate.of(2026, 10, 1));

        Sale mainSale = new Sale();
        mainSale.setId(201L);
        mainSale.setAssetId(10L);
        mainSale.setSaleScope("ASSET");
        mainSale.setSalePrice(new BigDecimal("695.00"));
        mainSale.setSaleDate(LocalDate.of(2026, 12, 11));

        var history = new java.util.ArrayList<Sale>();
        history.add(mainSale);

        when(assets.findByIdForUpdate(10L)).thenReturn(asset);
        when(assets.findById(10L)).thenReturn(asset);
        when(purchases.findById(102L)).thenReturn(accessory);
        when(purchases.findByAssetId(10L)).thenReturn(List.of(primary, accessory));
        when(sales.findByAssetId(10L)).thenReturn(history);
        when(sales.insert(any())).thenAnswer(invocation -> {
            Sale saved = invocation.getArgument(0);
            saved.setId(202L);
            history.add(saved);
            return 1;
        });
        when(sales.findById(202L)).thenAnswer(invocation -> history.get(1));

        AssetSellRequest request = new AssetSellRequest();
        request.setSaleScope(SaleScope.ACCESSORY);
        request.setPurchaseId(102L);
        request.setSalePrice(new BigDecimal("200.00"));
        request.setSaleDate(LocalDate.of(2026, 12, 11));

        SaleDTO accessorySale = service(assets, purchases, sales).sellAsset(10L, request);
        assertEquals(SaleScope.ACCESSORY, accessorySale.saleScope());
        assertEquals(102L, accessorySale.purchaseId());
        assertEquals(71L, accessorySale.useDays());
        assertEquals(new BigDecimal("199.00"), accessorySale.lossAmount());
        assertEquals(new BigDecimal("2.80"), accessorySale.dailyUsageCost());
        assertEquals(new BigDecimal("84.08"), accessorySale.monthlyUsageCost());
    }

    @Test
    void enrichesAssetSummaryWithLatestObservedPriceAndRate() {
        AssetMapper assets = mock(AssetMapper.class);
        PurchaseMapper purchases = mock(PurchaseMapper.class);
        SaleMapper sales = mock(SaleMapper.class);
        AssetPriceHistoryMapper priceHistories = mock(AssetPriceHistoryMapper.class);

        DeviceAsset asset = new DeviceAsset();
        asset.setId(30L);
        asset.setName("XM5");
        asset.setStatus("使用中");
        asset.setPurchaseDate(LocalDate.of(2026, 10, 1));
        when(assets.findAll(any(), any(), any(), any(), any(), any(), any(), any(), any())).thenReturn(List.of(asset));

        Purchase primary = new Purchase();
        primary.setId(1L);
        primary.setAssetId(30L);
        primary.setType("PRIMARY");
        primary.setPrice(new BigDecimal("1000.00"));
        primary.setPurchaseDate(LocalDate.of(2026, 10, 1));
        when(purchases.findByAssetId(30L)).thenReturn(List.of(primary));
        when(sales.findByAssetId(30L)).thenReturn(List.of());

        com.digiledger.backend.model.entity.AssetPriceHistory h1 = new com.digiledger.backend.model.entity.AssetPriceHistory();
        h1.setId(1L);
        h1.setAssetId(30L);
        h1.setPrice(new BigDecimal("800.00"));
        h1.setObservedDate(LocalDate.of(2026, 10, 15));

        com.digiledger.backend.model.entity.AssetPriceHistory h2 = new com.digiledger.backend.model.entity.AssetPriceHistory();
        h2.setId(2L);
        h2.setAssetId(30L);
        h2.setPrice(new BigDecimal("500.00"));
        h2.setObservedDate(LocalDate.of(2026, 11, 1));
        when(priceHistories.findByAssetIds(List.of(30L))).thenReturn(List.of(h1, h2));

        AssetServiceImpl svc = new AssetServiceImpl(assets, standaloneUpgradeService(), purchases, sales,
                mock(DictCategoryMapper.class), mock(DictBrandMapper.class), mock(DictPlatformMapper.class),
                mock(DictTagMapper.class), mock(AssetTagMapMapper.class), priceHistories,
                new ObjectMapper(), mock(StoragePathHelper.class));

        var list = svc.listAssets(null, null, null, null, null, null);
        assertEquals(1, list.size());
        var summary = list.get(0);
        assertEquals(new BigDecimal("1000.00"), summary.primaryPrice());
        assertEquals(new BigDecimal("500.00"), summary.latestObservedPrice());
        assertEquals(LocalDate.of(2026, 11, 1), summary.latestObservedDate());
        assertEquals(new BigDecimal("-50.0"), summary.priceChangeRate());
        assertEquals(2, summary.priceHistoryCount());
    }

    @Test
    void batchUpdateAppliesStatusCategoryAndTags() {
        AssetMapper assets = mock(AssetMapper.class);
        AssetTagMapMapper tagMaps = mock(AssetTagMapMapper.class);
        DictCategoryMapper categories = mock(DictCategoryMapper.class);
        DictTagMapper tags = mock(DictTagMapper.class);

        DictCategory category = new DictCategory();
        category.setId(5L);
        category.setName("相机");
        category.setLevel(1);
        when(categories.findAll()).thenReturn(List.of(category));

        DeviceAsset a1 = new DeviceAsset();
        a1.setId(1L);
        a1.setName("A");
        a1.setCategoryId(9L);
        DeviceAsset a2 = new DeviceAsset();
        a2.setId(2L);
        a2.setName("B");
        a2.setCategoryId(9L);
        when(assets.findByIds(List.of(1L, 2L))).thenReturn(List.of(a1, a2));
        when(assets.findSuccessorsInOtherCategoriesForUpdate(anyLong(), eq(5L))).thenReturn(List.of());
        when(tagMaps.findTagIdsByAssetId(1L)).thenReturn(List.of(10L));
        when(tagMaps.findTagIdsByAssetId(2L)).thenReturn(List.of());

        DictTag tagA = new DictTag();
        tagA.setId(10L);
        tagA.setName("主相机");
        DictTag tagB = new DictTag();
        tagB.setId(11L);
        tagB.setName("备用");
        when(tags.findByIds(List.of(10L, 11L))).thenReturn(List.of(tagA, tagB));
        when(tags.findByIds(List.of(10L))).thenReturn(List.of(tagA));

        AssetServiceImpl service = new AssetServiceImpl(assets, standaloneUpgradeService(),
                mock(PurchaseMapper.class), mock(SaleMapper.class), categories, mock(DictBrandMapper.class),
                mock(DictPlatformMapper.class), tags, tagMaps, new ObjectMapper(), mock(StoragePathHelper.class));

        AssetBatchUpdateRequest request = new AssetBatchUpdateRequest();
        request.setAssetIds(List.of(1L, 2L, 1L)); // 含重复项，应去重处理
        request.setStatus("已闲置");
        request.setCategoryId(5L);
        request.setAddTagIds(List.of(10L, 11L));
        request.setRemoveTagIds(List.of(10L));

        service.batchUpdateAssets(request);

        verify(assets).lockUpgradeRelationships();
        verify(assets).batchUpdateStatus(List.of(1L, 2L), "已闲置");
        verify(assets).updateCategory(1L, 5L, "/5");
        verify(assets).updateCategory(2L, 5L, "/5");
        // 添加标签：物品1已有标签10，仅补插11；物品2插入10、11。
        ArgumentCaptor<List<AssetTagMap>> insertCaptor = ArgumentCaptor.forClass(List.class);
        verify(tagMaps, times(2)).batchInsert(insertCaptor.capture());
        List<AssetTagMap> firstInsert = insertCaptor.getAllValues().get(0);
        List<AssetTagMap> secondInsert = insertCaptor.getAllValues().get(1);
        assertEquals(1, firstInsert.size());
        assertEquals(11L, firstInsert.get(0).getTagId());
        assertEquals(2, secondInsert.size());
        verify(tagMaps).deleteByAssetIdAndTagIds(1L, List.of(10L));
        verify(tagMaps).deleteByAssetIdAndTagIds(2L, List.of(10L));
    }

    @Test
    void batchUpdateRejectsEmptySelectionAndInvalidStatus() {
        AssetMapper assets = mock(AssetMapper.class);
        AssetServiceImpl service = new AssetServiceImpl(assets, standaloneUpgradeService(),
                mock(PurchaseMapper.class), mock(SaleMapper.class), mock(DictCategoryMapper.class),
                mock(DictBrandMapper.class), mock(DictPlatformMapper.class), mock(DictTagMapper.class),
                mock(AssetTagMapMapper.class), new ObjectMapper(), mock(StoragePathHelper.class));

        AssetBatchUpdateRequest empty = new AssetBatchUpdateRequest();
        empty.setAssetIds(List.of());
        assertThrows(BizException.class, () -> service.batchUpdateAssets(empty));

        AssetBatchUpdateRequest badStatus = new AssetBatchUpdateRequest();
        badStatus.setAssetIds(List.of(1L));
        badStatus.setStatus("不存在的状态");
        when(assets.findByIds(List.of(1L))).thenReturn(List.of(new DeviceAsset()));
        assertThrows(BizException.class, () -> service.batchUpdateAssets(badStatus));
    }

    private AssetServiceImpl service(AssetMapper assets, PurchaseMapper purchases, SaleMapper sales) {
        return service(assets, purchases, sales, mock(DictCategoryMapper.class));
    }

    private AssetServiceImpl service(AssetMapper assets, PurchaseMapper purchases, SaleMapper sales, DictCategoryMapper categories) {
        return new AssetServiceImpl(assets, standaloneUpgradeService(), purchases, sales,
                categories, mock(DictBrandMapper.class), mock(DictPlatformMapper.class),
                mock(DictTagMapper.class), mock(AssetTagMapMapper.class), new ObjectMapper(), mock(StoragePathHelper.class));
    }

    private EquipUpgradeService standaloneUpgradeService() {
        EquipUpgradeService upgradeService = mock(EquipUpgradeService.class);
        when(upgradeService.getAssetUpgradeContext(anyLong())).thenReturn(AssetUpgradeContext.STANDALONE);
        return upgradeService;
    }

    @Test
    void projectsTheRoutePredecessorAndKeepsGalleryIndependentOfPurchases() {
        AssetMapper assets = mock(AssetMapper.class);
        EquipUpgradeService upgrades = mock(EquipUpgradeService.class);
        PurchaseMapper purchases = mock(PurchaseMapper.class);
        DeviceAsset current = new DeviceAsset();
        current.setId(10L);
        current.setCategoryId(4L);
        current.setPredecessorAssetId(99L);
        current.setCoverImageUrl("uploads/front.png");
        current.setGalleryImages("[\"https://example.com/back.png\"]");
        DeviceAsset previous = new DeviceAsset();
        previous.setId(9L);
        when(assets.findById(10L)).thenReturn(current);
        when(assets.findById(9L)).thenReturn(previous);
        when(assets.findByIdForUpdate(10L)).thenReturn(current);
        when(upgrades.getAssetUpgradeContext(10L)).thenReturn(new AssetUpgradeContext(List.of(2L), 9L, false, true));
        AssetServiceImpl service = new AssetServiceImpl(assets, upgrades, purchases, mock(SaleMapper.class),
                mock(DictCategoryMapper.class), mock(DictBrandMapper.class), mock(DictPlatformMapper.class),
                mock(DictTagMapper.class), mock(AssetTagMapMapper.class), new ObjectMapper(),
                new StoragePathHelper(new StorageProperties()));

        AssetDetailDTO detail = service.getAssetDetail(10L);
        assertEquals(9L, detail.predecessorAsset().id());
        assertEquals(List.of("/oss/digiledger/uploads/front.png", "https://example.com/back.png"), detail.imageUrls());
        assertTrue(detail.purchases().isEmpty());
        service.updateAssetPredecessor(10L, null);
        verify(upgrades).updateAssetPredecessor(10L, null);
        verify(assets, never()).updatePredecessor(anyLong(), any());
    }
}

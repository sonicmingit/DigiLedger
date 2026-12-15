package com.digiledger.backend.service;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.config.StorageProperties;
import com.digiledger.backend.mapper.AssetMapper;
import com.digiledger.backend.mapper.AssetPriceHistoryMapper;
import com.digiledger.backend.mapper.DictPlatformMapper;
import com.digiledger.backend.mapper.PurchaseMapper;
import com.digiledger.backend.model.dto.asset.AssetPriceHistoryRecordDTO;
import com.digiledger.backend.model.dto.asset.AssetPriceHistoryRequest;
import com.digiledger.backend.model.dto.asset.AssetPriceHistoryViewDTO;
import com.digiledger.backend.model.entity.AssetPriceHistory;
import com.digiledger.backend.model.entity.DeviceAsset;
import com.digiledger.backend.model.entity.DictPlatform;
import com.digiledger.backend.model.entity.Purchase;
import com.digiledger.backend.service.impl.AssetPriceHistoryServiceImpl;
import com.digiledger.backend.util.StoragePathHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AssetPriceHistoryServiceTest {

    private StoragePathHelper storagePathHelper() {
        StorageProperties props = new StorageProperties();
        props.setBucket("digiledger");
        return new StoragePathHelper(props);
    }

    private AssetPriceHistoryServiceImpl newService(
            AssetMapper assets,
            PurchaseMapper purchases,
            DictPlatformMapper platforms,
            AssetPriceHistoryMapper histories) {
        return new AssetPriceHistoryServiceImpl(
                assets, purchases, platforms, histories, new ObjectMapper(), storagePathHelper()
        );
    }

    @Test
    void computesBaselineSummaryDiffsAndAttachments() {
        AssetMapper assets = mock(AssetMapper.class);
        PurchaseMapper purchases = mock(PurchaseMapper.class);
        DictPlatformMapper platforms = mock(DictPlatformMapper.class);
        AssetPriceHistoryMapper histories = mock(AssetPriceHistoryMapper.class);

        DeviceAsset asset = new DeviceAsset();
        asset.setId(10L);
        asset.setName("Sony WH-1000XM5");
        asset.setPurchaseDate(LocalDate.of(2026, 10, 1));
        when(assets.findById(10L)).thenReturn(asset);

        Purchase primary = new Purchase();
        primary.setId(1L);
        primary.setAssetId(10L);
        primary.setType("PRIMARY");
        primary.setPrice(new BigDecimal("1000.00"));
        primary.setPurchaseDate(LocalDate.of(2026, 10, 1));
        primary.setPlatformName("京东自营");
        when(purchases.findByAssetId(10L)).thenReturn(List.of(primary));

        AssetPriceHistory h1 = new AssetPriceHistory();
        h1.setId(101L);
        h1.setAssetId(10L);
        h1.setPrice(new BigDecimal("780.00"));
        h1.setObservedDate(LocalDate.of(2026, 10, 20));
        h1.setPlatformName("淘宝");
        h1.setAttachments("[\"2026/10/shot1.png\"]");

        AssetPriceHistory h2 = new AssetPriceHistory();
        h2.setId(102L);
        h2.setAssetId(10L);
        h2.setPrice(new BigDecimal("500.00"));
        h2.setObservedDate(LocalDate.of(2026, 11, 5));
        h2.setPlatformName("拼多多");
        h2.setProductLink("https://example.com/item");
        h2.setNotes("百亿补贴腰斩");
        when(histories.findByAssetId(10L)).thenReturn(List.of(h1, h2));

        AssetPriceHistoryViewDTO view = newService(assets, purchases, platforms, histories).getPriceHistory(10L);

        assertNotNull(view.baseline());
        assertEquals(new BigDecimal("1000.00"), view.baseline().price());
        assertEquals(LocalDate.of(2026, 10, 1), view.baseline().purchaseDate());
        assertEquals("京东自营", view.baseline().platformName());

        assertEquals(2, view.summary().recordCount());
        assertEquals(new BigDecimal("500.00"), view.summary().latestPrice());
        assertEquals(new BigDecimal("-500.00"), view.summary().changeFromBaseline());
        assertEquals(new BigDecimal("-50.0"), view.summary().changeRateFromBaseline());
        assertEquals(new BigDecimal("500.00"), view.summary().lowestPrice());
        assertEquals("拼多多", view.summary().lowestPlatformName());
        assertEquals(new BigDecimal("1000.00"), view.summary().highestPrice());
        assertEquals(new BigDecimal("-50.0"), view.summary().maxDropRateFromBaseline());

        assertEquals(2, view.records().size());
        AssetPriceHistoryRecordDTO first = view.records().get(0);
        assertEquals(19L, first.daysAfterPurchase());
        assertEquals(new BigDecimal("-220.00"), first.diffFromBaseline());
        assertEquals(new BigDecimal("-22.0"), first.diffRateFromBaseline());
        assertEquals(new BigDecimal("-220.00"), first.diffFromPrevious());
        assertEquals(List.of("/oss/digiledger/2026/10/shot1.png"), first.attachments());

        AssetPriceHistoryRecordDTO second = view.records().get(1);
        assertEquals(35L, second.daysAfterPurchase());
        assertEquals(new BigDecimal("-280.00"), second.diffFromPrevious());
        assertEquals("https://example.com/item", second.productLink());
    }

    @Test
    void createsRecordWithPlatformDictAndNormalizesAttachmentKeys() {
        AssetMapper assets = mock(AssetMapper.class);
        PurchaseMapper purchases = mock(PurchaseMapper.class);
        DictPlatformMapper platforms = mock(DictPlatformMapper.class);
        AssetPriceHistoryMapper histories = mock(AssetPriceHistoryMapper.class);

        DeviceAsset asset = new DeviceAsset();
        asset.setId(7L);
        when(assets.findById(7L)).thenReturn(asset);
        when(purchases.findByAssetId(7L)).thenReturn(List.of());

        DictPlatform platform = new DictPlatform();
        platform.setId(3L);
        platform.setName("拼多多");
        when(platforms.findById(3L)).thenReturn(platform);

        List<AssetPriceHistory> stored = new ArrayList<>();
        when(histories.insert(any())).thenAnswer(invocation -> {
            AssetPriceHistory entity = invocation.getArgument(0);
            entity.setId(55L);
            stored.add(entity);
            return 1;
        });
        when(histories.findByAssetId(7L)).thenAnswer(invocation -> stored);

        AssetPriceHistoryRequest req = new AssetPriceHistoryRequest();
        req.setPrice(new BigDecimal("499.50"));
        req.setObservedDate(LocalDate.of(2026, 11, 11));
        req.setPlatformId(3L);
        req.setProductLink("  https://pdd.example/deal  ");
        req.setAttachments(List.of("/oss/digiledger/2026/11/deal.png"));
        req.setNotes("  双11好价  ");

        AssetPriceHistoryRecordDTO created = newService(assets, purchases, platforms, histories).createRecord(7L, req);

        assertEquals(55L, created.id());
        assertEquals("拼多多", created.platformName());
        assertEquals("https://pdd.example/deal", created.productLink());
        assertEquals("双11好价", created.notes());
        assertEquals(List.of("/oss/digiledger/2026/11/deal.png"), created.attachments());
        assertEquals("[\"2026/11/deal.png\"]", stored.get(0).getAttachments());
    }

    @Test
    void rejectsUpdatingOrDeletingRecordBelongingToAnotherAsset() {
        AssetMapper assets = mock(AssetMapper.class);
        PurchaseMapper purchases = mock(PurchaseMapper.class);
        DictPlatformMapper platforms = mock(DictPlatformMapper.class);
        AssetPriceHistoryMapper histories = mock(AssetPriceHistoryMapper.class);

        DeviceAsset asset = new DeviceAsset();
        asset.setId(10L);
        when(assets.findById(10L)).thenReturn(asset);

        AssetPriceHistory otherRecord = new AssetPriceHistory();
        otherRecord.setId(99L);
        otherRecord.setAssetId(20L);
        when(histories.findById(99L)).thenReturn(otherRecord);

        var service = newService(assets, purchases, platforms, histories);
        BizException ex = assertThrows(BizException.class, () -> service.deleteRecord(10L, 99L));
        assertEquals(ErrorCode.VALIDATION_ERROR, ex.getErrorCode());
        verify(histories, never()).deleteById(any());
    }

    @Test
    void supportsFreeTextPlatformAndEarlierObservedDateOnUpdate() {
        AssetMapper assets = mock(AssetMapper.class);
        PurchaseMapper purchases = mock(PurchaseMapper.class);
        DictPlatformMapper platforms = mock(DictPlatformMapper.class);
        AssetPriceHistoryMapper histories = mock(AssetPriceHistoryMapper.class);

        DeviceAsset asset = new DeviceAsset();
        asset.setId(10L);
        asset.setPurchaseDate(LocalDate.of(2026, 10, 10));
        when(assets.findById(10L)).thenReturn(asset);

        Purchase primary = new Purchase();
        primary.setId(1L);
        primary.setAssetId(10L);
        primary.setType("PRIMARY");
        primary.setPrice(new BigDecimal("1000.00"));
        primary.setPurchaseDate(LocalDate.of(2026, 10, 10));
        when(purchases.findByAssetId(10L)).thenReturn(List.of(primary));

        AssetPriceHistory existing = new AssetPriceHistory();
        existing.setId(88L);
        existing.setAssetId(10L);
        existing.setPrice(new BigDecimal("900.00"));
        existing.setObservedDate(LocalDate.of(2026, 10, 20));
        when(histories.findById(88L)).thenReturn(existing);
        when(histories.findByAssetId(10L)).thenAnswer(invocation -> List.of(existing));

        AssetPriceHistoryRequest req = new AssetPriceHistoryRequest();
        req.setPrice(new BigDecimal("1100.00"));
        req.setObservedDate(LocalDate.of(2026, 10, 1));
        req.setPlatformName("  线下专卖店  ");
        req.setNotes("首发原价");

        AssetPriceHistoryRecordDTO updated = newService(assets, purchases, platforms, histories)
                .updateRecord(10L, 88L, req);

        verify(histories).update(existing);
        assertNull(updated.platformId());
        assertEquals("线下专卖店", updated.platformName());
        assertEquals(-9L, updated.daysAfterPurchase());
        assertEquals(new BigDecimal("100.00"), updated.diffFromBaseline());
        assertEquals(new BigDecimal("10.0"), updated.diffRateFromBaseline());
    }
}

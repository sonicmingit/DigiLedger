package com.digiledger.backend.service;

import com.digiledger.backend.mapper.AssetMapper;
import com.digiledger.backend.mapper.WishlistMapper;
import com.digiledger.backend.mapper.WishlistPriceHistoryMapper;
import com.digiledger.backend.model.dto.asset.AssetCreateRequest;
import com.digiledger.backend.model.dto.wishlist.WishlistPriceRequest;
import com.digiledger.backend.model.entity.WishlistItem;
import com.digiledger.backend.service.impl.WishlistServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WishlistAgentTest {
    @Mock AssetMapper assets;
    @Mock WishlistMapper wishes;
    @Mock WishlistPriceHistoryMapper history;
    @InjectMocks WishlistServiceImpl service;

    @Test void retryKeepsOriginalPurchaseSnapshot() {
        var item = new WishlistItem();
        item.setConvertedAssetId(42L);
        when(wishes.findByIdForUpdate(8L)).thenReturn(item);
        assertEquals(42L, service.markPurchased(8L, new AssetCreateRequest()));
        verify(wishes).findByIdForUpdate(8L);
        verifyNoMoreInteractions(wishes);
    }

    @Test void olderPriceStillEntersHistoryWhenConditionalUpdateSkipsIt() {
        var item = new WishlistItem();
        item.setStatus("已购买");
        when(wishes.findById(8L)).thenReturn(item);
        var instant = OffsetDateTime.parse("2026-10-01T10:00:00-05:00");
        var local = instant.atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
        service.updatePrice(8L, new WishlistPriceRequest(BigDecimal.TEN, instant));
        verify(history).insert(argThat(point -> local.equals(point.getCapturedAt())));
        verify(wishes).updateCurrentPrice(8L, BigDecimal.TEN, local);
    }
}

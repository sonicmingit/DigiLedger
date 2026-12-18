package com.digiledger.backend.openapi;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.mapper.AssetMapper;
import com.digiledger.backend.mapper.PurchaseMapper;
import com.digiledger.backend.mapper.SaleMapper;
import com.digiledger.backend.mapper.WishlistMapper;
import com.digiledger.backend.model.entity.DeviceAsset;
import com.digiledger.backend.model.entity.Purchase;
import com.digiledger.backend.model.entity.Sale;
import com.digiledger.backend.service.AssetService;
import com.digiledger.backend.service.EquipUpgradeService;
import com.digiledger.backend.service.PurchaseService;
import com.digiledger.backend.service.WishlistService;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OpenRecordServiceTest {
    @Test void wishlistRequiresOnePrimaryAndUsesItsDate() throws Exception {
        var json = JsonMapper.builder().findAndAddModules().build();
        var wishes = mock(WishlistService.class);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var service = new OpenRecordService(mock(AssetService.class), mock(PurchaseService.class), wishes,
                    mock(AssetMapper.class), mock(PurchaseMapper.class), mock(SaleMapper.class),
                    mock(WishlistMapper.class), new AgentInput(json), json, factory.getValidator(),
                    mock(EquipUpgradeService.class));
            var body = (ObjectNode) json.readTree("""
                    {"name":"相机","categoryId":3,"status":"使用中"}
                    """);
            assertThrows(IllegalArgumentException.class, () -> service.purchaseWish(8L, body));
            var primary = body.putArray("purchases").addObject().put("type", "PRIMARY")
                    .put("price", 100).put("purchaseDate", "2026-10-09");
            body.put("purchaseDate", "2026-10-10");
            assertThrows(IllegalArgumentException.class, () -> service.purchaseWish(8L, body));
            body.remove("purchaseDate");
            service.purchaseWish(8L, body);
            verify(wishes).markPurchased(eq(8L), argThat(a -> LocalDate.of(2026, 10, 9).equals(a.getPurchaseDate())));
            body.withArray("purchases").add(primary);
            assertThrows(IllegalArgumentException.class, () -> service.purchaseWish(8L, body));
            verifyNoMoreInteractions(wishes);
        }
    }

    @Test void purchasePatchPreservesExistingFieldsAndRejectsWrongAssetOrBrokenSaleLink() throws Exception {
        var json = JsonMapper.builder().findAndAddModules().build();
        var purchaseService = mock(PurchaseService.class);
        var assetMapper = mock(AssetMapper.class);
        var purchaseMapper = mock(PurchaseMapper.class);
        var saleMapper = mock(SaleMapper.class);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var service = new OpenRecordService(mock(AssetService.class), purchaseService, mock(WishlistService.class),
                    assetMapper, purchaseMapper, saleMapper, mock(WishlistMapper.class), new AgentInput(json), json,
                    factory.getValidator(), mock(EquipUpgradeService.class));
            var purchase = new Purchase();
            purchase.setAssetId(42L);
            purchase.setType("ACCESSORY");
            purchase.setName("充电器");
            purchase.setPrice(new BigDecimal("99"));
            purchase.setPurchaseDate(LocalDate.of(2026, 12, 10));
            purchase.setAttachments("[\"uploads/receipt.png\"]");
            purchase.setNotes("旧备注");
            when(assetMapper.findByIdForUpdate(anyLong())).thenReturn(new DeviceAsset());
            when(purchaseMapper.findById(7L)).thenReturn(purchase);

            ObjectNode patch = json.createObjectNode().putNull("notes");
            assertEquals(ErrorCode.PURCHASE_NOT_FOUND,
                    assertThrows(BizException.class, () -> service.patchPurchase(10, 7, patch)).getErrorCode());
            verifyNoInteractions(purchaseService);

            service.patchPurchase(42, 7, patch);
            verify(purchaseService).updatePurchase(eq(7L), argThat(request ->
                    request.getAssetId().equals(42L) && request.getPrice().compareTo(purchase.getPrice()) == 0
                            && purchase.getPurchaseDate().equals(request.getPurchaseDate())
                            && List.of("uploads/receipt.png").equals(request.getAttachments()) && request.getNotes() == null));

            when(saleMapper.findByPurchaseId(7L)).thenReturn(new Sale());
            assertEquals(ErrorCode.PURCHASE_SALE_CONFLICT,
                    assertThrows(BizException.class, () -> service.deletePurchase(42, 7)).getErrorCode());
            assertEquals(ErrorCode.PURCHASE_SALE_CONFLICT,
                    assertThrows(BizException.class, () -> service.patchPurchase(42, 7,
                            json.createObjectNode().put("type", "SERVICE"))).getErrorCode());
            verifyNoMoreInteractions(purchaseService);
        }
    }
}

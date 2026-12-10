package com.digiledger.backend.openapi;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.mapper.AssetMapper;
import com.digiledger.backend.mapper.PurchaseMapper;
import com.digiledger.backend.mapper.SaleMapper;
import com.digiledger.backend.mapper.WishlistMapper;
import com.digiledger.backend.model.dto.asset.AssetSellRequest;
import com.digiledger.backend.model.dto.asset.PurchaseUpsertRequest;
import com.digiledger.backend.model.dto.asset.SaleDTO;
import com.digiledger.backend.model.dto.asset.TagDTO;
import com.digiledger.backend.model.dto.wishlist.WishlistPriceRequest;
import com.digiledger.backend.model.dto.wishlist.WishlistRequest;
import com.digiledger.backend.model.entity.Purchase;
import com.digiledger.backend.service.AssetService;
import com.digiledger.backend.service.PurchaseService;
import com.digiledger.backend.service.WishlistService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
public class OpenRecordService {
    private final AssetService assets;
    private final PurchaseService purchases;
    private final WishlistService wishlist;
    private final AssetMapper assetMapper;
    private final PurchaseMapper purchaseMapper;
    private final SaleMapper saleMapper;
    private final WishlistMapper wishlistMapper;
    private final AgentInput input;
    private final ObjectMapper json;
    private final Validator validator;

    public OpenRecordService(AssetService assets, PurchaseService purchases, WishlistService wishlist,
                             AssetMapper assetMapper, PurchaseMapper purchaseMapper, SaleMapper saleMapper,
                             WishlistMapper wishlistMapper, AgentInput input, ObjectMapper json, Validator validator) {
        this.assets = assets;
        this.purchases = purchases;
        this.wishlist = wishlist;
        this.assetMapper = assetMapper;
        this.purchaseMapper = purchaseMapper;
        this.saleMapper = saleMapper;
        this.wishlistMapper = wishlistMapper;
        this.input = input;
        this.json = json;
        this.validator = validator;
    }

    public long createPurchase(long assetId, ObjectNode body) {
        input.validate(body, input.schema("PurchaseRecordCreate"), "body");
        return purchases.createPurchase(purchaseRequest(assetId, body));
    }

    @Transactional
    public void patchPurchase(long assetId, long purchaseId, ObjectNode patch) {
        var schema = input.schema("PurchaseRecordPatch");
        input.validate(patch, schema, "patch");
        lockAsset(assetId);
        var current = purchase(assetId, purchaseId);
        if (patch.has("type") && !current.getType().equals(patch.get("type").asText())) {
            ensurePurchaseHasNoSale(purchaseId);
        }
        var source = withAttachments(current, current.getAttachments(), patch);
        purchases.updatePurchase(purchaseId, purchaseRequest(assetId, merge(source, schema, patch)));
    }

    @Transactional
    public void deletePurchase(long assetId, long purchaseId) {
        lockAsset(assetId);
        purchase(assetId, purchaseId);
        ensurePurchaseHasNoSale(purchaseId);
        purchases.deletePurchase(purchaseId);
    }

    public SaleDTO createSale(long assetId, ObjectNode body) {
        input.validate(body, input.schema("SaleRecordCreate"), "body");
        return assets.sellAsset(assetId, request(body, AssetSellRequest.class));
    }

    @Transactional
    public SaleDTO patchSale(long assetId, long saleId, ObjectNode patch) {
        var schema = input.schema("SaleRecordPatch");
        input.validate(patch, schema, "patch");
        lockAsset(assetId);
        var current = saleMapper.findById(saleId);
        if (current == null || !Objects.equals(current.getAssetId(), assetId)) throw new BizException(ErrorCode.SALE_NOT_FOUND);
        var source = withAttachments(current, current.getAttachments(), patch);
        return assets.updateSale(assetId, saleId, request(merge(source, schema, patch), AssetSellRequest.class));
    }

    public long createWishlist(ObjectNode body) {
        input.validate(body, input.schema("WishlistCreate"), "body");
        return wishlist.create(request(body, WishlistRequest.class));
    }

    @Transactional
    public void patchWishlist(long id, ObjectNode patch) {
        var schema = input.schema("WishlistPatch");
        input.validate(patch, schema, "patch");
        var current = wishlistMapper.findByIdForUpdate(id);
        if (current == null) throw new BizException(ErrorCode.WISHLIST_NOT_FOUND);
        ObjectNode source = json.valueToTree(current);
        source.set("tagIds", json.valueToTree(wishlist.getById(id).tags().stream().map(TagDTO::id).toList()));
        wishlist.update(id, request(merge(source, schema, patch), WishlistRequest.class));
    }

    public void updateWishlistPrice(long id, ObjectNode body) {
        input.validate(body, input.schema("WishlistPrice"), "body");
        wishlist.updatePrice(id, request(body, WishlistPriceRequest.class));
    }

    private void lockAsset(long assetId) {
        if (assetMapper.findByIdForUpdate(assetId) == null) throw new BizException(ErrorCode.ASSET_NOT_FOUND);
    }

    private Purchase purchase(long assetId, long purchaseId) {
        var current = purchaseMapper.findById(purchaseId);
        if (current == null || !Objects.equals(current.getAssetId(), assetId)) throw new BizException(ErrorCode.PURCHASE_NOT_FOUND);
        return current;
    }

    private void ensurePurchaseHasNoSale(long purchaseId) {
        if (saleMapper.findByPurchaseId(purchaseId) != null) {
            throw new BizException(ErrorCode.PURCHASE_SALE_CONFLICT, "购买记录已关联配件出售，无法删除或更改类型");
        }
    }

    private PurchaseUpsertRequest purchaseRequest(long assetId, ObjectNode body) {
        return request(body.deepCopy().put("assetId", assetId), PurchaseUpsertRequest.class);
    }

    private ObjectNode withAttachments(Object record, String attachments, ObjectNode patch) {
        ObjectNode source = json.valueToTree(record);
        if (!patch.has("attachments") && attachments != null) {
            try {
                source.set("attachments", json.readTree(attachments));
            } catch (JsonProcessingException ex) {
                throw new IllegalArgumentException("已有附件数据无法读取，请提供完整的 attachments 字段后重试");
            }
        }
        return source;
    }

    private ObjectNode merge(ObjectNode source, ObjectNode schema, ObjectNode patch) {
        ObjectNode merged = json.createObjectNode();
        schema.path("properties").fieldNames().forEachRemaining(field -> {
            JsonNode value = patch.has(field) ? patch.get(field) : source.get(field);
            if (value != null) merged.set(field, value);
        });
        return merged;
    }

    private <T> T request(ObjectNode body, Class<T> type) {
        T value = json.convertValue(body, type);
        var violations = validator.validate(value);
        if (!violations.isEmpty()) throw new ConstraintViolationException(violations);
        return value;
    }
}

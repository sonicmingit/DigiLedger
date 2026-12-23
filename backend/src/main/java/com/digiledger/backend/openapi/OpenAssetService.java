package com.digiledger.backend.openapi;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.mapper.AssetMapper;
import com.digiledger.backend.model.dto.asset.AssetCreateRequest;
import com.digiledger.backend.service.AssetService;
import com.digiledger.backend.util.StoragePathHelper;

import java.util.stream.StreamSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Set;

@Service
public class OpenAssetService {
    static final Set<String> FIELDS = Set.of("name", "categoryId", "brandId", "brand", "model", "serialNo",
            "specifications", "specItems", "predecessorAssetId", "status", "purchaseDate", "retiredDate", "coverImageUrl", "imageUrls", "relatedLinks",
            "manualUseMonths", "notes", "tagIds");
    private final AssetService assets;
    private final AssetMapper mapper;
    private final ObjectMapper json;
    private final Validator validator;
    private final StoragePathHelper storage;
    public OpenAssetService(AssetService assets, AssetMapper mapper, ObjectMapper json, Validator validator, StoragePathHelper storage) {
        this.assets = assets; this.mapper = mapper; this.json = json; this.validator = validator; this.storage = storage;
    }

    @Transactional
    public void patch(Long id, ObjectNode patch) {
        if (patch == null || patch.isEmpty()) throw new BizException(ErrorCode.VALIDATION_ERROR, "请提供需要修改的字段");
        patch.fieldNames().forEachRemaining(field -> {
            if (!FIELDS.contains(field)) throw new BizException(ErrorCode.VALIDATION_ERROR, "不支持修改字段：" + field);
        });
        mapper.lockUpgradeRelationships();
        var entity = mapper.findByIdForUpdate(id);
        if (entity == null) throw new BizException(ErrorCode.ASSET_NOT_FOUND);
        var detail = assets.getAssetDetail(id);
        ObjectNode source = json.valueToTree(entity);
        ObjectNode merged = json.createObjectNode();
        for (String field : FIELDS) if (source.has(field)) merged.set(field, source.get(field));
        merged.remove("predecessorAssetId");
        // Stored related links are JSON text; API requests need the actual array.
        merged.set("relatedLinks", json.valueToTree(detail.relatedLinks()));
        merged.set("tagIds", json.valueToTree(detail.tags().stream().map(tag -> tag.id()).toList()));
        patch.fields().forEachRemaining(entry -> merged.set(entry.getKey(), entry.getValue()));
        if (patch.hasNonNull("imageUrls") && !patch.has("coverImageUrl")) {
            // 更换整组图片时沿用仍在组内的封面，否则交给物品服务选首图。
            String currentCover = entity.getCoverImageUrl();
            boolean keepsCover = patch.get("imageUrls").isArray() && currentCover != null
                    && StreamSupport.stream(patch.get("imageUrls").spliterator(), false)
                            .anyMatch(image -> image.isTextual() && currentCover.equals(storage.toStoredReference(image.asText())));
            if (!keepsCover) merged.putNull("coverImageUrl");
        }
        if (patch.has("specItems") && !patch.has("specifications")) {
            merged.remove("specifications");
        }
        AssetCreateRequest request = json.convertValue(merged, AssetCreateRequest.class);
        var violations = validator.validate(request);
        if (!violations.isEmpty()) throw new ConstraintViolationException(violations);
        // null purchases means preserve all existing financial records in AssetService.
        assets.updateAsset(id, request);
    }
}

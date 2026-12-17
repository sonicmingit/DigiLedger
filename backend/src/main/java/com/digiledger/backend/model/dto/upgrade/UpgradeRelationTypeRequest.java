package com.digiledger.backend.model.dto.upgrade;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** 切换已存在的横向关系类型。 */
public record UpgradeRelationTypeRequest(
        @NotNull @Pattern(regexp = "PARALLEL|ALTERNATIVE", message = "同级关系仅支持 PARALLEL 或 ALTERNATIVE")
        String relationType
) {
}

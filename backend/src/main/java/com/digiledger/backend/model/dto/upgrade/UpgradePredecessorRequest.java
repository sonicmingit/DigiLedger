package com.digiledger.backend.model.dto.upgrade;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** 改接前代，可携带已预览的旧连接，确保提交时替换预期的关系。 */
public record UpgradePredecessorRequest(
        @NotNull @Min(1) Long predecessorNodeId,
        boolean insert,
        @Min(1) Long predecessorLinkId,
        @Min(1) Long successorLinkId
) {
}

package com.digiledger.backend.model.dto.upgrade;

import java.util.List;

/** 物品在未归档路线中的前代判定结果。 */
public record AssetUpgradeContext(List<Long> routeIds, Long predecessorAssetId, boolean ambiguous, boolean editable) {
    public static final AssetUpgradeContext STANDALONE = new AssetUpgradeContext(List.of(), null, false, true);

    public boolean managedByRoute() {
        return !routeIds.isEmpty();
    }
}

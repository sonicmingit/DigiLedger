package com.digiledger.backend.model.dto.upgrade;

/** 一条路线节点记录及其可用于物品比较的直接前代。 */
public record AssetUpgradeMembership(Long routeId, Long nodeId, Long predecessorAssetId) {
}

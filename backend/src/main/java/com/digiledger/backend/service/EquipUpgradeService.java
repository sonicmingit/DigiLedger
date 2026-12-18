package com.digiledger.backend.service;

import com.digiledger.backend.model.dto.upgrade.*;

import java.util.List;

/**
 * 装备升级路线图服务。
 */
public interface EquipUpgradeService {

    List<EquipUpgradeRouteDTO> listRoutes();

    Long createRoute(EquipUpgradeRouteRequest request);

    void updateRoute(Long id, EquipUpgradeRouteRequest request);

    void deleteRoute(Long id);

    Long addNode(Long routeId, EquipUpgradeNodeRequest request);
    void updateNode(Long routeId, Long nodeId, EquipUpgradeNodeRequest request);

    /** 删除节点，可选将唯一的直接前后代连成一条关系。 */
    void deleteNode(Long routeId, Long nodeId, boolean reconnect);
    /** 更换节点前代，并移动该节点及其沿原列可达的后续节点。 */
    void changePredecessor(Long routeId, Long nodeId, UpgradePredecessorRequest request);

    Long addLink(Long routeId, EquipUpgradeLinkRequest request);

    /** 保留关系 ID 与端点，在并行和备用两种横向类型间切换。 */
    void changeRelationType(Long routeId, Long linkId, UpgradeRelationTypeRequest request);
    void deleteLink(Long routeId, Long linkId);

    UpgradeRouteGraphDTO getRouteGraph(Long routeId);

    /** 读取物品前代的路线归属和可编辑性。 */
    AssetUpgradeContext getAssetUpgradeContext(Long assetId);

    /** 在唯一且无歧义的路线内改接或解除物品的直接前代。 */
    void updateAssetPredecessor(Long assetId, Long predecessorId);
}

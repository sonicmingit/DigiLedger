package com.digiledger.backend.mapper;

import com.digiledger.backend.model.entity.EquipUpgradeNode;
import com.digiledger.backend.model.dto.upgrade.AssetUpgradeMembership;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface EquipUpgradeNodeMapper {

    List<EquipUpgradeNode> findByRouteId(@Param("routeId") Long routeId);

    /** 查询未归档路线的真实物品节点，以及同类别的直接前代。 */
    List<AssetUpgradeMembership> findAssetUpgradeMemberships(@Param("assetId") Long assetId);

    /** 查询同一路线中仍有效的真实物品节点，用于阻止重复挂载。 */
    EquipUpgradeNode findActiveByRouteAndAsset(@Param("routeId") Long routeId,
                                                @Param("assetId") Long assetId);

    int insert(EquipUpgradeNode node);
    int update(EquipUpgradeNode node);

    int softDelete(@Param("id") Long id);

    int softDeleteByRoute(@Param("routeId") Long routeId);
    
    int softDeleteByAssetId(@Param("assetId") Long assetId);

    /** 心愿变为已购物品后，保留节点 ID 和关系，仅替换为真实物品引用。 */
    int bindWishlistNodesToAsset(@Param("routeId") Long routeId, @Param("wishlistId") Long wishlistId,
                                  @Param("assetId") Long assetId);

    /** 锁定指定路线目前仍引用该心愿的节点。 */
    List<Long> findWishlistNodeIdsForUpdate(@Param("routeId") Long routeId, @Param("wishlistId") Long wishlistId);

    /** 查询心愿关联的路线，用于按固定顺序锁定。 */
    List<Long> findActiveRouteIdsByWishlist(@Param("wishlistId") Long wishlistId);

    /** 保存根据显式关系计算的节点位置。 */
    int updateLayout(EquipUpgradeNode node);
}

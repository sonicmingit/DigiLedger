package com.digiledger.backend.mapper;

import com.digiledger.backend.model.entity.EquipUpgradeLink;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface EquipUpgradeLinkMapper {

    List<EquipUpgradeLink> findByRouteId(@Param("routeId") Long routeId);

    int insert(EquipUpgradeLink link);

    int softDelete(@Param("id") Long id);


    int softDeleteByRoute(@Param("routeId") Long routeId);

    /** 原地更新横向关系的类型。 */
    int updateRelationType(@Param("routeId") Long routeId, @Param("id") Long id,
                           @Param("relationType") String relationType);
}

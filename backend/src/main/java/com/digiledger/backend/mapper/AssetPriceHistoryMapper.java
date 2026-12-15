package com.digiledger.backend.mapper;

import com.digiledger.backend.model.entity.AssetPriceHistory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface AssetPriceHistoryMapper {

    List<AssetPriceHistory> findByAssetId(@Param("assetId") Long assetId);

    List<AssetPriceHistory> findByAssetIds(@Param("assetIds") List<Long> assetIds);

    AssetPriceHistory findById(@Param("id") Long id);

    int insert(AssetPriceHistory record);

    int update(AssetPriceHistory record);

    int deleteById(@Param("id") Long id);
}

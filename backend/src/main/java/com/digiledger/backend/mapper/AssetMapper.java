package com.digiledger.backend.mapper;

import com.digiledger.backend.model.entity.DeviceAsset;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.ResultMap;

import java.util.List;

@Mapper
public interface AssetMapper {

    /** 在事务开始时串行化物品前代、分类和路线关系写入。 */
    @Select("SELECT id FROM asset_upgrade_write_lock WHERE id = 1 FOR UPDATE")
    int lockUpgradeRelationships();

    List<DeviceAsset> findAll(@Param("status") String status,
                              @Param("keyword") String keyword,
                              @Param("categoryId") Long categoryId,
                              @Param("categoryPathLike") String categoryPathLike,
                              @Param("categoryPathSuffix") String categoryPathSuffix,
                              @Param("brandId") Long brandId,
                              @Param("platformId") Long platformId,
                              @Param("tagIds") List<Long> tagIds,
                              @Param("tagCount") Integer tagCount);

    List<IntakeRow> inspectAssets(@Param("keyword") String keyword, @Param("afterId") long afterId,
                                  @Param("limit") int limit);

    record IntakeRow(long id, String name, String model, String status, String relatedLinks,
                     boolean missingCover, boolean missingSpecs, int primaryCount,
                     boolean missingWarranty, boolean hasAssetSale, boolean pendingNote) {}

    DeviceAsset findById(@Param("id") Long id);

    List<DeviceAsset> findPredecessorOptions(@Param("categoryId") Long categoryId,
                                            @Param("keyword") String keyword,
                                            @Param("excludeId") Long excludeId);

    List<Long> findSuccessorsInOtherCategoriesForUpdate(@Param("id") Long id, @Param("categoryId") Long categoryId);

    int updatePredecessor(@Param("id") Long id, @Param("predecessorId") Long predecessorId);

    @Select("SELECT * FROM device_asset WHERE id = #{id} FOR UPDATE")
    @ResultMap("assetResultMap")
    DeviceAsset findByIdForUpdate(@Param("id") Long id);

    int insert(DeviceAsset asset);

    int update(DeviceAsset asset);

    int delete(@Param("id") Long id);

    int updateStatus(@Param("id") Long id, @Param("status") String status);

    int batchUpdateStatus(@Param("ids") List<Long> ids, @Param("status") String status);

    int updateCategory(@Param("id") Long id, @Param("categoryId") Long categoryId, @Param("categoryPath") String categoryPath);

    int updatePrimaryInfo(@Param("id") Long id,
                          @Param("purchaseId") Long purchaseId,
                          @Param("purchaseDate") java.time.LocalDate purchaseDate);

    int updateCoverImage(@Param("id") Long id, @Param("coverImageUrl") String coverImageUrl);

    List<DeviceAsset> findByIds(@Param("ids") List<Long> ids);

    int updateStatusAndRetiredDate(@Param("id") Long id,
                                   @Param("status") String status,
                                   @Param("retiredDate") java.time.LocalDate retiredDate);

    long countByCategory(@Param("categoryId") Long categoryId,
                         @Param("categoryPathLike") String categoryPathLike,
                         @Param("categoryPathSuffix") String categoryPathSuffix);

    int updateCategoryPathForCategory(@Param("categoryId") Long categoryId,
                                      @Param("categoryPath") String categoryPath);

    long countByBrand(@Param("brandId") Long brandId);
}

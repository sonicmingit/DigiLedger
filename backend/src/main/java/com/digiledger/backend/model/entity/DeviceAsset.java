package com.digiledger.backend.model.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class DeviceAsset {
    /** 主键 ID */
    private Long id;
    /** 物品名称 */
    private String name;
    /** 类别 ID */
    private Long categoryId;
    /** 类别路径（/1/2/3） */
    private String categoryPath;
    /** 品牌 ID */
    private Long brandId;
    /** 品牌名称 */
    private String brand;
    /** 型号 */
    private String model;
    /** 序列号 */
    private String serialNo;
    /** 自由填写的主商品配置规格 */
    private String specifications;
    /** 同类别的上代物品，删除上代物品时自动解除关联。 */
    private Long predecessorAssetId;
    /** 状态（中文枚举） */
    private String status;
    /** 首次购买记录 ID（冗余） */
    private Long purchaseId;
    /** 首次购买日期（冗余） */
    private LocalDate purchaseDate;
    /** 启用日期：兼容旧库的非空字段，默认与购买日期保持一致。 */
    private LocalDate enabledDate;
    /** 报废日期 */
    private LocalDate retiredDate;
    /** 封面图 URL */
    private String coverImageUrl;
    /** 封面之外的物品图片，以 JSON 数组保存。 */
    private String galleryImages;
    /** 相关链接 JSON */
    private String relatedLinks;
    /** 手动填写的使用时长（月） */
    private Integer manualUseMonths;
    /** 备注 */
    private String notes;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}

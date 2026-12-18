package com.digiledger.backend.model.dto.asset;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.LocalDate;
import java.util.List;

/**
 * 资产创建请求。
 */
@Data
public class AssetCreateRequest {

    @NotBlank(message = "名称不能为空")
    @Size(max = 200, message = "名称长度需在 200 字以内")
    private String name;

    @NotNull(message = "类别不能为空")
    private Long categoryId;

    private Long brandId;

    @Size(max = 100, message = "品牌长度需在 100 字以内")
    private String brand;

    @Size(max = 200, message = "型号长度需在 200 字以内")
    private String model;

    @Size(max = 200, message = "序列号长度需在 200 字以内")
    private String serialNo;

    private String specifications;

    /** 结构化配置规格列表，传入时优先于 specifications，服务端会同步格式化写入 specifications。 */
    @Size(max = 50, message = "配置规格最多 50 项")
    private List<@Valid AssetSpecItemDTO> specItems;

    @JsonIgnore
    private boolean specItemsSpecified;

    public void setSpecItems(List<AssetSpecItemDTO> specItems) {
        this.specItems = specItems;
        this.specItemsSpecified = true;
    }

    @Positive(message = "上代产品ID必须为正数")
    private Long predecessorAssetId;

    /** 省略字段保留关联，显式 null 解除关联，兼容旧客户端。 */
    @JsonIgnore
    private boolean predecessorAssetSpecified;

    public void setPredecessorAssetId(Long predecessorAssetId) {
        this.predecessorAssetId = predecessorAssetId;
        this.predecessorAssetSpecified = true;
    }

    @NotBlank(message = "状态不能为空")
    private String status;

    private LocalDate purchaseDate;

    private LocalDate retiredDate;

    @Size(max = 500, message = "封面 URL 过长")
    private String coverImageUrl;

    /** 物品图片全量列表。省略保留相册，空列表清空相册。 */
    @Size(max = 30, message = "物品图片最多 30 张")
    private List<@NotBlank @Size(max = 500, message = "图片 URL 过长") String> imageUrls;

    @Size(max = 20, message = "相关链接最多 20 条")
    private List<@Valid AssetRelatedLinkRequest> relatedLinks;

    @PositiveOrZero(message = "使用时间不能为负数")
    private Integer manualUseMonths;

    private String notes;

    private List<@NotNull(message = "标签ID不能为空") Long> tagIds;

    @Valid
    private List<PurchaseRequest> purchases;
}

package com.digiledger.backend.model.dto.asset;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 物品批量更新请求，可一次提交状态、分类与标签增删中的若干项。
 * <p>除 {@code assetIds} 外其余字段均可选，但至少需要提供一项待修改内容。</p>
 */
@Data
public class AssetBatchUpdateRequest {

    /** 目标物品 ID 集合，去重后必须非空。 */
    @NotEmpty(message = "请选择至少一个物品")
    private List<@NotNull(message = "物品ID不能为空") @Min(value = 1, message = "物品ID必须为正数") Long> assetIds;

    /** 批量修改的目标状态，可选。 */
    private String status;

    /** 批量修改的目标分类 ID，可选。 */
    @Min(value = 1, message = "分类ID必须为正数")
    private Long categoryId;

    /** 批量添加的标签 ID 集合，可选。 */
    private List<@NotNull(message = "标签ID不能为空") @Min(value = 1, message = "标签ID必须为正数") Long> addTagIds;

    /** 批量删除的标签 ID 集合，可选。 */
    private List<@NotNull(message = "标签ID不能为空") @Min(value = 1, message = "标签ID必须为正数") Long> removeTagIds;
}

package com.digiledger.backend.model.dto.dict;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 品牌创建/更新请求。
 */
@Data
public class BrandRequest {

    @NotBlank(message = "品牌名称不能为空")
    @Size(max = 100, message = "品牌名称长度需在 100 字以内")
    private String name;

    @Size(max = 100, message = "别名长度需在 100 字以内")
    private String alias;

    @Size(max = 10, message = "首字母长度需在 10 字以内")
    private String initial;

    /** 图标标识（preset:brand/...）或对象存储路径 */
    @Size(max = 500, message = "图标路径长度需在 500 字符以内")
    private String icon;

    private Integer sort;

}

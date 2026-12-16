package com.digiledger.backend.model.dto.dict;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 平台创建/更新请求。
 */
@Data
public class PlatformRequest {

    @NotBlank(message = "平台名称不能为空")
    @Size(max = 100, message = "平台名称长度需在 100 字以内")
    private String name;

    @Size(max = 255, message = "平台链接长度需在 255 字以内")
    private String link;

    /** 图标标识（preset:platform/...）或对象存储路径 */
    @Size(max = 500, message = "图标路径长度需在 500 字符以内")
    private String icon;

    private Integer sort = 0;
}

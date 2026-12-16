package com.digiledger.backend.model.dto.asset;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 物品配置规格单项（参数名 + 参数值）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AssetSpecItemDTO {

    /** 参数名，兼容旧版无标签纯文本时可为空。 */
    @Size(max = 100, message = "规格参数名长度需在 100 字以内")
    private String label;

    /** 参数值。 */
    @NotBlank(message = "规格参数值不能为空")
    @Size(max = 1000, message = "规格参数值长度需在 1000 字以内")
    private String value;
}

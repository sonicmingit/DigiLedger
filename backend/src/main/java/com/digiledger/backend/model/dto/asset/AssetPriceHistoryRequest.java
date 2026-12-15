package com.digiledger.backend.model.dto.asset;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 新增或编辑主商品历史价格记录请求体。
 */
@Data
public class AssetPriceHistoryRequest {

    @NotNull(message = "请填写观测价格")
    @DecimalMin(value = "0.00", message = "观测价格不能为负数")
    private BigDecimal price;

    @NotNull(message = "请选择发现日期")
    private LocalDate observedDate;

    private Long platformId;

    @Size(max = 100, message = "平台名称不能超过 100 个字符")
    private String platformName;

    @Size(max = 2000, message = "链接地址不能超过 2000 个字符")
    private String productLink;

    private List<String> attachments;

    @Size(max = 2000, message = "备注不能超过 2000 个字符")
    private String notes;
}

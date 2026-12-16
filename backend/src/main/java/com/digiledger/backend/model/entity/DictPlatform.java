package com.digiledger.backend.model.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 平台字典实体。
 */
@Data
public class DictPlatform {
    /** 主键 ID */
    private Long id;
    /** 平台名称 */
    private String name;
    /** 平台链接 */
    private String link;
    /** 图标标识（preset:...）或对象存储路径 */
    private String icon;
    /** 排序值 */
    private Integer sort;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}

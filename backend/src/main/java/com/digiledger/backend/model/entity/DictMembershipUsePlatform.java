package com.digiledger.backend.model.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 数字会员使用平台字典实体。 */
@Data
public class DictMembershipUsePlatform {
    private Long id;
    private String code;
    private String name;
    private String icon;
    private Integer sort;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

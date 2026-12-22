package com.digiledger.backend.model.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 数字会员快捷登录渠道字典实体。 */
@Data
public class DictMembershipQuickLogin {
    private Long id;
    private String code;
    private String name;
    private String icon;
    private String color;
    private Integer sort;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

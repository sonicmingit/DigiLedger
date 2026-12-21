package com.digiledger.backend.model.entity;

import lombok.Data;
import java.time.LocalDateTime;

/** 数字会员独立分类字典实体。 */
@Data
public class DictMembershipCategory {
    private Long id;
    private String code;
    private String name;
    private String color;
    private Integer sort;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

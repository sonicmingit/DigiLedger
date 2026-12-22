package com.digiledger.backend.model.entity;

import lombok.Data;
import java.time.LocalDateTime;

/** 数字会员常用登录信息预设实体（ACCOUNT | EMAIL | PHONE，禁存密码）。 */
@Data
public class MembershipLoginPreset {
    private Long id;
    private String presetType;
    private String label;
    private String value;
    private Integer sort;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

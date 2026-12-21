package com.digiledger.backend.model.entity;

import lombok.Data;
import java.time.LocalDateTime;

/** 外部导入来源映射实体（保留全部来源及逻辑删除墓碑）。 */
@Data
public class MembershipImportSource {
    private Long id;
    private String sourceSystem;
    private String sourceScope;
    private String sourceRecordId;
    private String sourcePayloadHash;
    private Long membershipId;
    private Long recordId;
    private String resolution;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

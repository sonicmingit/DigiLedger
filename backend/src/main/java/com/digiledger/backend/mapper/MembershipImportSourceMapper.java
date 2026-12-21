package com.digiledger.backend.mapper;

import com.digiledger.backend.model.entity.MembershipImportSource;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MembershipImportSourceMapper {
    MembershipImportSource findByKey(@Param("sourceSystem") String sourceSystem,
                                     @Param("sourceScope") String sourceScope,
                                     @Param("sourceRecordId") String sourceRecordId);
    int insert(MembershipImportSource source);
    int updateHash(@Param("id") Long id, @Param("sourcePayloadHash") String sourcePayloadHash);
}

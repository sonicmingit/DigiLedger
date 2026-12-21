package com.digiledger.backend.mapper;

import com.digiledger.backend.model.entity.MembershipRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface MembershipRecordMapper {
    List<MembershipRecord> findByMembershipId(@Param("membershipId") Long membershipId);
    List<MembershipRecord> findByMembershipIds(@Param("ids") List<Long> ids);
    List<MembershipRecord> findAllActive();
    MembershipRecord findById(@Param("id") Long id);
    MembershipRecord findByIdAndMembership(@Param("id") Long id, @Param("membershipId") Long membershipId);
    MembershipRecord findByClientRequestId(@Param("clientRequestId") String clientRequestId);
    MembershipRecord findBySourceRecordKey(@Param("sourceRecordKey") String sourceRecordKey);
    int countByPlatformAll(@Param("platformId") Long platformId);
    int insert(MembershipRecord record);
    int update(MembershipRecord record);
    int updateExhaustedDate(@Param("id") Long id, @Param("exhaustedDate") java.time.LocalDate exhaustedDate);
    int softDelete(@Param("id") Long id);
    int softDeleteByMembershipId(@Param("membershipId") Long membershipId);
}

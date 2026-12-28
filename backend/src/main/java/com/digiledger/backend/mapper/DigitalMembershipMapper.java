package com.digiledger.backend.mapper;

import com.digiledger.backend.model.entity.DigitalMembership;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface DigitalMembershipMapper {
    List<DigitalMembership> findAllActive();
    DigitalMembership findById(@Param("id") Long id);
    DigitalMembership findByIdIncludeDeleted(@Param("id") Long id);
    DigitalMembership findByIdForUpdate(@Param("id") Long id);
    DigitalMembership findByClientRequestId(@Param("clientRequestId") String clientRequestId);
    List<String> findAllActiveIcons();
    int insert(DigitalMembership entity);
    int update(DigitalMembership entity);
    int updateDerivedDates(DigitalMembership entity);
    int updateIntent(@Param("id") Long id, @Param("renewalIntent") String renewalIntent);
    int updateManualStatus(@Param("id") Long id, @Param("manualStatus") String manualStatus);
    int updateRemainingBalance(@Param("id") Long id, @Param("remainingBalance") BigDecimal remainingBalance);
    int softDelete(@Param("id") Long id);
}

package com.digiledger.backend.mapper;

import com.digiledger.backend.model.entity.MembershipLoginPreset;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 数字会员常用登录信息预设 Mapper。 */
@Mapper
public interface MembershipLoginPresetMapper {
    List<MembershipLoginPreset> findAll(@Param("presetType") String presetType);
    MembershipLoginPreset findById(@Param("id") Long id);
    MembershipLoginPreset findByTypeAndValue(@Param("presetType") String presetType, @Param("value") String value);
    int insert(MembershipLoginPreset preset);
    int update(MembershipLoginPreset preset);
    int delete(@Param("id") Long id);
}

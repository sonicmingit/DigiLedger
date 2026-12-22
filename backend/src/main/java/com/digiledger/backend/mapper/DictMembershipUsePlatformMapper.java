package com.digiledger.backend.mapper;

import com.digiledger.backend.model.entity.DictMembershipUsePlatform;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 数字会员使用平台字典 Mapper。 */
@Mapper
public interface DictMembershipUsePlatformMapper {
    List<DictMembershipUsePlatform> findAll();
    DictMembershipUsePlatform findById(@Param("id") Long id);
    DictMembershipUsePlatform findByCode(@Param("code") String code);
    DictMembershipUsePlatform findByName(@Param("name") String name);
    List<String> findAllActiveIcons();
    int insert(DictMembershipUsePlatform entity);
    int update(DictMembershipUsePlatform entity);
    int delete(@Param("id") Long id);
}

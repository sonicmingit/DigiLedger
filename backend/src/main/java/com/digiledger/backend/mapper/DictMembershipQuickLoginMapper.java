package com.digiledger.backend.mapper;

import com.digiledger.backend.model.entity.DictMembershipQuickLogin;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 数字会员快捷登录渠道字典 Mapper。 */
@Mapper
public interface DictMembershipQuickLoginMapper {
    List<DictMembershipQuickLogin> findAll();
    DictMembershipQuickLogin findById(@Param("id") Long id);
    DictMembershipQuickLogin findByCode(@Param("code") String code);
    DictMembershipQuickLogin findByName(@Param("name") String name);
    List<String> findAllActiveIcons();
    int insert(DictMembershipQuickLogin entity);
    int update(DictMembershipQuickLogin entity);
    int delete(@Param("id") Long id);
}

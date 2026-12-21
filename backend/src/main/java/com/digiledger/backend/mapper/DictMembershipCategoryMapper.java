package com.digiledger.backend.mapper;

import com.digiledger.backend.model.entity.DictMembershipCategory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface DictMembershipCategoryMapper {
    List<DictMembershipCategory> findAll();
    DictMembershipCategory findById(@Param("id") Long id);
    DictMembershipCategory findByCode(@Param("code") String code);
    DictMembershipCategory findByNameIgnoreCase(@Param("name") String name);
    int insert(DictMembershipCategory category);
    int update(DictMembershipCategory category);
    int delete(@Param("id") Long id);
    int countMembershipsAll(@Param("categoryId") Long categoryId);
}

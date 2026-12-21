package com.digiledger.backend.service.impl;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.mapper.DictMembershipCategoryMapper;
import com.digiledger.backend.mapper.DigitalMembershipMapper;
import com.digiledger.backend.mapper.MembershipRecordMapper;
import com.digiledger.backend.model.dto.membership.MembershipRequests.CategoryRequest;
import com.digiledger.backend.model.dto.membership.MembershipResponses.CategoryDTO;
import com.digiledger.backend.model.entity.DictMembershipCategory;
import com.digiledger.backend.model.entity.DigitalMembership;
import com.digiledger.backend.model.entity.MembershipRecord;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

/** 数字会员独立分类字典服务。 */
@Service
public class MembershipCategoryService {

    private final DictMembershipCategoryMapper categoryMapper;
    private final DigitalMembershipMapper membershipMapper;
    private final MembershipRecordMapper recordMapper;

    public MembershipCategoryService(DictMembershipCategoryMapper categoryMapper,
                                     DigitalMembershipMapper membershipMapper,
                                     MembershipRecordMapper recordMapper) {
        this.categoryMapper = categoryMapper;
        this.membershipMapper = membershipMapper;
        this.recordMapper = recordMapper;
    }

    public List<CategoryDTO> list(boolean includeStats) {
        List<DictMembershipCategory> cats = categoryMapper.findAll();
        if (!includeStats) {
            return cats.stream()
                    .map(c -> new CategoryDTO(c.getId(), c.getCode(), c.getName(), c.getColor(),
                            c.getSort() == null ? 0 : c.getSort(), null, null))
                    .toList();
        }
        List<DigitalMembership> memberships = membershipMapper.findAllActive();
        Map<Long, Integer> countMap = new HashMap<>();
        Map<Long, Long> membershipCat = new HashMap<>();
        for (DigitalMembership m : memberships) {
            if (m.getCategoryId() != null) {
                countMap.merge(m.getCategoryId(), 1, Integer::sum);
                membershipCat.put(m.getId(), m.getCategoryId());
            }
        }
        Map<Long, BigDecimal> spendMap = new HashMap<>();
        for (MembershipRecord r : recordMapper.findAllActive()) {
            Long cid = membershipCat.get(r.getMembershipId());
            if (cid != null && r.getAmountCny() != null) {
                spendMap.merge(cid, r.getAmountCny(), BigDecimal::add);
            }
        }
        return cats.stream()
                .map(c -> new CategoryDTO(
                        c.getId(), c.getCode(), c.getName(), c.getColor(),
                        c.getSort() == null ? 0 : c.getSort(),
                        countMap.getOrDefault(c.getId(), 0),
                        spendMap.getOrDefault(c.getId(), BigDecimal.ZERO)))
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CategoryRequest req) {
        if (req.code() == null || req.code().isBlank()) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "新建分类时 code 不能为空");
        }
        String code = req.code().trim().toLowerCase(Locale.ROOT);
        String name = req.name().trim();
        if (categoryMapper.findByCode(code) != null) {
            throw new BizException(ErrorCode.MEMBERSHIP_CATEGORY_CONFLICT, "分类编码已存在");
        }
        if (categoryMapper.findByNameIgnoreCase(name) != null) {
            throw new BizException(ErrorCode.MEMBERSHIP_CATEGORY_CONFLICT, "分类名称已存在");
        }
        DictMembershipCategory entity = new DictMembershipCategory();
        entity.setCode(code);
        entity.setName(name);
        entity.setColor(req.color());
        entity.setSort(req.sort() == null ? 0 : req.sort());
        try {
            categoryMapper.insert(entity);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ErrorCode.MEMBERSHIP_CATEGORY_CONFLICT, "分类编码或名称已存在");
        }
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, CategoryRequest req) {
        DictMembershipCategory existing = categoryMapper.findById(id);
        if (existing == null) {
            throw new BizException(ErrorCode.MEMBERSHIP_CATEGORY_NOT_FOUND);
        }
        String nextCode = existing.getCode();
        if (req.code() != null && !req.code().isBlank()) {
            String candidate = req.code().trim().toLowerCase(Locale.ROOT);
            if ("other".equals(existing.getCode()) && !"other".equals(candidate)) {
                throw new BizException(ErrorCode.MEMBERSHIP_CATEGORY_CONFLICT, "内置分类 other 不可修改编码");
            }
            DictMembershipCategory byCode = categoryMapper.findByCode(candidate);
            if (byCode != null && !Objects.equals(byCode.getId(), id)) {
                throw new BizException(ErrorCode.MEMBERSHIP_CATEGORY_CONFLICT, "分类编码已存在");
            }
            nextCode = candidate;
        }
        String name = req.name().trim();
        DictMembershipCategory byName = categoryMapper.findByNameIgnoreCase(name);
        if (byName != null && !Objects.equals(byName.getId(), id)) {
            throw new BizException(ErrorCode.MEMBERSHIP_CATEGORY_CONFLICT, "分类名称已存在");
        }
        existing.setCode(nextCode);
        existing.setName(name);
        existing.setColor(req.color());
        existing.setSort(req.sort() == null ? 0 : req.sort());
        try {
            categoryMapper.update(existing);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ErrorCode.MEMBERSHIP_CATEGORY_CONFLICT, "分类编码或名称已存在");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        DictMembershipCategory existing = categoryMapper.findById(id);
        if (existing == null) {
            throw new BizException(ErrorCode.MEMBERSHIP_CATEGORY_NOT_FOUND);
        }
        if ("other".equals(existing.getCode())) {
            throw new BizException(ErrorCode.MEMBERSHIP_CATEGORY_CONFLICT, "内置分类 other 不可删除");
        }
        if (categoryMapper.countMembershipsAll(id) > 0) {
            throw new BizException(ErrorCode.MEMBERSHIP_CATEGORY_CONFLICT, "分类已被会员记录（含历史记录）引用，无法删除");
        }
        categoryMapper.delete(id);
    }
}

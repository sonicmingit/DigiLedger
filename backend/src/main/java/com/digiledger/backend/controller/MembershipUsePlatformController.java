package com.digiledger.backend.controller;

import com.digiledger.backend.common.ApiResponse;
import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.mapper.DictMembershipUsePlatformMapper;
import com.digiledger.backend.model.entity.DictMembershipUsePlatform;
import com.digiledger.backend.util.DictIconHelper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** 数字会员使用平台字典维护接口（全平台 / Windows / macOS / Linux / Android / iOS / Web / 服务等）。 */
@RestController
@RequestMapping("/api/membership-use-platforms")
public class MembershipUsePlatformController {

    private static final Pattern CODE_PATTERN = Pattern.compile("^[a-z0-9][a-z0-9_-]*$");

    private final DictMembershipUsePlatformMapper mapper;
    private final DictIconHelper dictIconHelper;

    public record UsePlatformDTO(Long id, String code, String name, String icon, String iconUrl, int sort) {}

    public record UsePlatformRequest(
            @NotBlank(message = "编码不能为空") @Size(max = 64, message = "编码不能超过 64 字") String code,
            @NotBlank(message = "名称不能为空") @Size(max = 100, message = "名称不能超过 100 字") String name,
            @Size(max = 500, message = "图标标识过长") String icon,
            Integer sort
    ) {}

    public MembershipUsePlatformController(DictMembershipUsePlatformMapper mapper, DictIconHelper dictIconHelper) {
        this.mapper = mapper;
        this.dictIconHelper = dictIconHelper;
    }

    @GetMapping
    public ApiResponse<List<UsePlatformDTO>> list() {
        List<UsePlatformDTO> rows = mapper.findAll().stream()
                .map(p -> new UsePlatformDTO(
                        p.getId(),
                        p.getCode(),
                        p.getName(),
                        p.getIcon(),
                        dictIconHelper.toDisplayValue(p.getIcon()),
                        p.getSort() == null ? 0 : p.getSort()
                ))
                .toList();
        return ApiResponse.success(rows);
    }

    @PostMapping
    public ApiResponse<Long> create(@RequestBody @Valid UsePlatformRequest req) {
        String code = normalizeCode(req.code());
        String name = req.name().trim();
        if (mapper.findByCode(code) != null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "使用平台编码已存在");
        }
        if (mapper.findByName(name) != null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "使用平台名称已存在");
        }
        DictMembershipUsePlatform entity = new DictMembershipUsePlatform();
        entity.setCode(code);
        entity.setName(name);
        entity.setIcon(dictIconHelper.normalizeForStorage(req.icon(), "use-platform"));
        entity.setSort(req.sort() == null ? 0 : req.sort());
        try {
            mapper.insert(entity);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "使用平台编码或名称已存在");
        }
        return ApiResponse.success(entity.getId());
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> update(@PathVariable("id") @Min(1) Long id,
                                    @RequestBody @Valid UsePlatformRequest req) {
        DictMembershipUsePlatform existing = mapper.findById(id);
        if (existing == null) {
            throw new BizException(ErrorCode.MEMBERSHIP_NOT_FOUND, "使用平台不存在");
        }
        String code = normalizeCode(req.code());
        String name = req.name().trim();
        DictMembershipUsePlatform dupCode = mapper.findByCode(code);
        if (dupCode != null && !Objects.equals(dupCode.getId(), id)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "使用平台编码已存在");
        }
        DictMembershipUsePlatform dupName = mapper.findByName(name);
        if (dupName != null && !Objects.equals(dupName.getId(), id)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "使用平台名称已存在");
        }
        existing.setCode(code);
        existing.setName(name);
        existing.setIcon(dictIconHelper.normalizeForStorage(req.icon(), "use-platform"));
        existing.setSort(req.sort() == null ? 0 : req.sort());
        mapper.update(existing);
        return ApiResponse.success();
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable("id") @Min(1) Long id) {
        mapper.delete(id);
        return ApiResponse.success();
    }

    private String normalizeCode(String raw) {
        String code = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (!CODE_PATTERN.matcher(code).matches()) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "编码仅支持小写字母、数字、下划线或短横线");
        }
        return code;
    }
}

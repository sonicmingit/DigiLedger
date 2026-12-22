package com.digiledger.backend.controller;

import com.digiledger.backend.common.ApiResponse;
import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.mapper.MembershipLoginPresetMapper;
import com.digiledger.backend.model.entity.MembershipLoginPreset;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** 数字会员常用登录信息预设维护接口（账号 / 邮箱 / 手机，禁存密码）。 */
@RestController
@RequestMapping("/api/settings/membership/login-presets")
public class MembershipLoginPresetController {

    private static final Set<String> ALLOWED_TYPES = Set.of("ACCOUNT", "EMAIL", "PHONE");
    private final MembershipLoginPresetMapper mapper;

    public record LoginPresetDTO(Long id, String presetType, String label, String value, int sort) {}

    public record LoginPresetRequest(
            @NotBlank(message = "类型不能为空") String presetType,
            @Size(max = 100, message = "备注标签不能超过 100 字") String label,
            @NotBlank(message = "内容不能为空") @Size(max = 200, message = "内容不能超过 200 字") String value,
            Integer sort
    ) {}

    public MembershipLoginPresetController(MembershipLoginPresetMapper mapper) {
        this.mapper = mapper;
    }

    @GetMapping
    public ApiResponse<List<LoginPresetDTO>> list(@RequestParam(name = "type", required = false) String type) {
        String filter = null;
        if (type != null && !type.isBlank()) {
            filter = normalizeType(type);
        }
        List<LoginPresetDTO> result = mapper.findAll(filter).stream()
                .map(p -> new LoginPresetDTO(p.getId(), p.getPresetType(), p.getLabel(), p.getValue(),
                        p.getSort() == null ? 0 : p.getSort()))
                .toList();
        return ApiResponse.success(result);
    }

    @PostMapping
    public ApiResponse<Long> create(@RequestBody @Valid LoginPresetRequest req) {
        String type = normalizeType(req.presetType());
        String val = req.value().trim();
        if (mapper.findByTypeAndValue(type, val) != null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "该常用登录信息已存在");
        }
        MembershipLoginPreset entity = new MembershipLoginPreset();
        entity.setPresetType(type);
        entity.setLabel(trimOrNull(req.label()));
        entity.setValue(val);
        entity.setSort(req.sort() == null ? 0 : req.sort());
        try {
            mapper.insert(entity);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "该常用登录信息已存在");
        }
        return ApiResponse.success(entity.getId());
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> update(@PathVariable("id") @Min(1) Long id,
                                    @RequestBody @Valid LoginPresetRequest req) {
        MembershipLoginPreset existing = mapper.findById(id);
        if (existing == null) {
            throw new BizException(ErrorCode.MEMBERSHIP_NOT_FOUND, "常用登录信息不存在");
        }
        String type = normalizeType(req.presetType());
        String val = req.value().trim();
        MembershipLoginPreset dup = mapper.findByTypeAndValue(type, val);
        if (dup != null && !Objects.equals(dup.getId(), id)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "该常用登录信息已存在");
        }
        existing.setPresetType(type);
        existing.setLabel(trimOrNull(req.label()));
        existing.setValue(val);
        existing.setSort(req.sort() == null ? 0 : req.sort());
        mapper.update(existing);
        return ApiResponse.success();
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable("id") @Min(1) Long id) {
        mapper.delete(id);
        return ApiResponse.success();
    }

    private String normalizeType(String raw) {
        String upper = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_TYPES.contains(upper)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "类型仅支持 ACCOUNT / EMAIL / PHONE");
        }
        return upper;
    }

    private String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}

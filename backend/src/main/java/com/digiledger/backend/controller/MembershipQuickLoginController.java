package com.digiledger.backend.controller;

import com.digiledger.backend.common.ApiResponse;
import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.mapper.DictMembershipQuickLoginMapper;
import com.digiledger.backend.model.entity.DictMembershipQuickLogin;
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

/** 数字会员快捷登录渠道字典维护接口（微信 / 支付宝 / Google / GitHub / Telegram / 其他等）。 */
@RestController
@RequestMapping("/api/membership-quick-logins")
public class MembershipQuickLoginController {

    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Z0-9][A-Z0-9_-]*$");

    private final DictMembershipQuickLoginMapper mapper;
    private final DictIconHelper dictIconHelper;

    public record QuickLoginDTO(Long id, String code, String name, String icon, String iconUrl, String color, int sort) {}

    public record QuickLoginRequest(
            @NotBlank(message = "编码不能为空") @Size(max = 64, message = "编码不能超过 64 字") String code,
            @NotBlank(message = "名称不能为空") @Size(max = 100, message = "名称不能超过 100 字") String name,
            @Size(max = 500, message = "图标标识过长") String icon,
            @Size(max = 16, message = "颜色格式过长") String color,
            Integer sort
    ) {}

    public MembershipQuickLoginController(DictMembershipQuickLoginMapper mapper, DictIconHelper dictIconHelper) {
        this.mapper = mapper;
        this.dictIconHelper = dictIconHelper;
    }

    @GetMapping
    public ApiResponse<List<QuickLoginDTO>> list() {
        List<QuickLoginDTO> rows = mapper.findAll().stream()
                .map(p -> new QuickLoginDTO(
                        p.getId(),
                        p.getCode(),
                        p.getName(),
                        p.getIcon(),
                        dictIconHelper.toDisplayValue(p.getIcon()),
                        p.getColor(),
                        p.getSort() == null ? 0 : p.getSort()
                ))
                .toList();
        return ApiResponse.success(rows);
    }

    @PostMapping
    public ApiResponse<Long> create(@RequestBody @Valid QuickLoginRequest req) {
        String code = normalizeCode(req.code());
        String name = req.name().trim();
        if (mapper.findByCode(code) != null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "快捷登录编码已存在");
        }
        if (mapper.findByName(name) != null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "快捷登录名称已存在");
        }
        DictMembershipQuickLogin entity = new DictMembershipQuickLogin();
        entity.setCode(code);
        entity.setName(name);
        entity.setIcon(dictIconHelper.normalizeForStorage(req.icon(), "quick-login"));
        entity.setColor(trimOrNull(req.color()));
        entity.setSort(req.sort() == null ? 0 : req.sort());
        try {
            mapper.insert(entity);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "快捷登录编码或名称已存在");
        }
        return ApiResponse.success(entity.getId());
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> update(@PathVariable("id") @Min(1) Long id,
                                    @RequestBody @Valid QuickLoginRequest req) {
        DictMembershipQuickLogin existing = mapper.findById(id);
        if (existing == null) {
            throw new BizException(ErrorCode.MEMBERSHIP_NOT_FOUND, "快捷登录渠道不存在");
        }
        String code = "OTHER".equals(existing.getCode()) ? "OTHER" : normalizeCode(req.code());
        String name = req.name().trim();
        DictMembershipQuickLogin dupCode = mapper.findByCode(code);
        if (dupCode != null && !Objects.equals(dupCode.getId(), id)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "快捷登录编码已存在");
        }
        DictMembershipQuickLogin dupName = mapper.findByName(name);
        if (dupName != null && !Objects.equals(dupName.getId(), id)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "快捷登录名称已存在");
        }
        existing.setCode(code);
        existing.setName(name);
        existing.setIcon(dictIconHelper.normalizeForStorage(req.icon(), "quick-login"));
        existing.setColor(trimOrNull(req.color()));
        existing.setSort(req.sort() == null ? 0 : req.sort());
        mapper.update(existing);
        return ApiResponse.success();
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable("id") @Min(1) Long id) {
        DictMembershipQuickLogin existing = mapper.findById(id);
        if (existing != null && "OTHER".equals(existing.getCode())) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "系统保留项「其他」不可删除");
        }
        mapper.delete(id);
        return ApiResponse.success();
    }

    private String normalizeCode(String raw) {
        String code = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        if (!CODE_PATTERN.matcher(code).matches()) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "编码仅支持大写字母、数字、下划线或短横线");
        }
        return code;
    }

    private String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}

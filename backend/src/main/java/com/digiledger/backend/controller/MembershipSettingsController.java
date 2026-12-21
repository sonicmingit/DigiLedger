package com.digiledger.backend.controller;

import com.digiledger.backend.common.ApiResponse;
import com.digiledger.backend.model.dto.membership.MembershipRequests.SettingRequest;
import com.digiledger.backend.model.dto.membership.MembershipResponses.SettingDTO;
import com.digiledger.backend.service.impl.MembershipSettingsService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** 数字会员独立全局提醒设置接口（不挂在 SettingsController /preferences 前缀下）。 */
@RestController
@RequestMapping("/api/settings/membership")
public class MembershipSettingsController {

    private final MembershipSettingsService service;

    public MembershipSettingsController(MembershipSettingsService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<SettingDTO> get() {
        return ApiResponse.success(service.get());
    }

    @PutMapping
    public ApiResponse<Void> update(@RequestBody @Valid SettingRequest request) {
        service.update(request.defaultRemindDays());
        return ApiResponse.success();
    }
}

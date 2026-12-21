package com.digiledger.backend.controller;

import com.digiledger.backend.common.ApiResponse;
import com.digiledger.backend.model.dto.membership.MembershipRequests.CategoryRequest;
import com.digiledger.backend.model.dto.membership.MembershipResponses.CategoryDTO;
import com.digiledger.backend.service.impl.MembershipCategoryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 数字会员独立分类字典接口。 */
@RestController
@RequestMapping("/api/membership-categories")
public class MembershipCategoryController {

    private final MembershipCategoryService service;

    public MembershipCategoryController(MembershipCategoryService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<List<CategoryDTO>> list(
            @RequestParam(name = "includeStats", defaultValue = "false") boolean includeStats) {
        return ApiResponse.success(service.list(includeStats));
    }

    @PostMapping
    public ApiResponse<Long> create(@RequestBody @Valid CategoryRequest request) {
        return ApiResponse.success(service.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> update(@PathVariable("id") @Min(1) Long id,
                                    @RequestBody @Valid CategoryRequest request) {
        service.update(id, request);
        return ApiResponse.success();
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable("id") @Min(1) Long id) {
        service.delete(id);
        return ApiResponse.success();
    }
}

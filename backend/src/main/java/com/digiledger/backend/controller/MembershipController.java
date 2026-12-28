package com.digiledger.backend.controller;

import com.digiledger.backend.common.ApiResponse;
import com.digiledger.backend.model.dto.export.DataExportDTO;
import com.digiledger.backend.model.dto.membership.MembershipRequests.*;
import com.digiledger.backend.model.dto.membership.MembershipResponses.*;
import com.digiledger.backend.service.impl.MembershipService;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/** 数字会员主档、消费流水、提醒、统计、导入与导出接口。 */
@RestController
@RequestMapping("/api/memberships")
public class MembershipController {

    private final MembershipService service;

    public MembershipController(MembershipService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<PageDTO> list(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "categoryId", required = false) Long categoryId,
            @RequestParam(name = "billingType", required = false) String billingType,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "statusIn", required = false) String statusIn,
            @RequestParam(name = "renewalIntent", required = false) String renewalIntent,
            @RequestParam(name = "platformId", required = false) Long platformId,
            @RequestParam(name = "expireBucket", required = false) String expireBucket,
            @RequestParam(name = "withinDays", required = false) Integer withinDays,
            @RequestParam(name = "noticeOnly", defaultValue = "false") boolean noticeOnly,
            @RequestParam(name = "includeOverdue", defaultValue = "false") boolean includeOverdue,
            @RequestParam(name = "includeMuted", defaultValue = "false") boolean includeMuted,
            @RequestParam(name = "sortBy", required = false) String sortBy,
            @RequestParam(name = "sortOrder", required = false) String sortOrder,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "pageSize", defaultValue = "20") int pageSize) {
        return ApiResponse.success(service.list(q, categoryId, billingType, status, statusIn,
                renewalIntent, platformId, expireBucket, withinDays, noticeOnly, includeOverdue, includeMuted,
                sortBy, sortOrder, page, pageSize));
    }

    @GetMapping("/expiring")
    public ApiResponse<ExpiringResponseDTO> expiring(
            @RequestParam(name = "withinDays", required = false) Integer withinDays,
            @RequestParam(name = "includeOverdue", defaultValue = "true") boolean includeOverdue,
            @RequestParam(name = "includeMuted", defaultValue = "false") boolean includeMuted,
            @RequestParam(name = "limit", defaultValue = "20") int limit) {
        return ApiResponse.success(service.expiring(withinDays, includeOverdue, includeMuted, limit));
    }

    @GetMapping("/summary")
    public ApiResponse<SummaryDTO> summary(
            @RequestParam(name = "dateFrom", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(name = "dateTo", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(name = "categoryId", required = false) Long categoryId,
            @RequestParam(name = "billingType", required = false) String billingType,
            @RequestParam(name = "granularity", defaultValue = "month") String granularity,
            @RequestParam(name = "analysisYear", required = false) Integer analysisYear) {
        return ApiResponse.success(service.summary(dateFrom, dateTo, categoryId, billingType, granularity, analysisYear));
    }

    @GetMapping("/exchange-rate")
    public ApiResponse<ExchangeRateDTO> exchangeRate(@RequestParam("currency") String currency) {
        return ApiResponse.success(service.fetchExchangeRate(currency));
    }

    @GetMapping("/export")
    public ApiResponse<DataExportDTO> export(
            @RequestParam(name = "format", defaultValue = "json") String format,
            @RequestParam(name = "scope", defaultValue = "memberships") String scope,
            @RequestParam(name = "categoryId", required = false) Long categoryId,
            @RequestParam(name = "billingType", required = false) String billingType,
            @RequestParam(name = "status", required = false) String status) {
        return ApiResponse.success(service.export(format, scope, categoryId, billingType, status));
    }

    @PostMapping("/import")
    public ApiResponse<ImportResponseDTO> importBatch(@RequestBody @Valid ImportRequest request) {
        return ApiResponse.success(service.importBatch(request));
    }

    @GetMapping("/{id}")
    public ApiResponse<DetailDTO> detail(@PathVariable("id") @Min(1) Long id) {
        return ApiResponse.success(service.detail(id));
    }

    @PostMapping("/{id}/license-key/reveal")
    public ApiResponse<RevealDTO> revealLicenseKey(@PathVariable("id") @Min(1) Long id,
                                                   HttpServletRequest request,
                                                   HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        HttpSession session = request.getSession(false);
        String sessionKey = session == null ? request.getRemoteAddr() : session.getId();
        return ApiResponse.success(service.revealLicenseKey(id, sessionKey));
    }

    @PostMapping
    public ApiResponse<Long> create(@RequestBody @Valid MembershipCreateRequest request) {
        return ApiResponse.success(service.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> update(@PathVariable("id") @Min(1) Long id,
                                    @RequestBody JsonNode body) {
        service.update(id, body);
        return ApiResponse.success();
    }

    @PatchMapping("/{id}/intent")
    public ApiResponse<PatchSnapshotDTO> updateIntent(@PathVariable("id") @Min(1) Long id,
                                                      @RequestBody @Valid IntentRequest request) {
        return ApiResponse.success(service.updateIntent(id, request));
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<PatchSnapshotDTO> updateStatus(@PathVariable("id") @Min(1) Long id,
                                                      @RequestBody @Valid StatusRequest request) {
        return ApiResponse.success(service.updateStatus(id, request));
    }

    @PatchMapping("/{id}/balance")
    public ApiResponse<PatchSnapshotDTO> updateBalance(@PathVariable("id") @Min(1) Long id,
                                                       @RequestBody @Valid BalanceRequest request) {
        return ApiResponse.success(service.updateBalance(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable("id") @Min(1) Long id) {
        service.delete(id);
        return ApiResponse.success();
    }

    @PostMapping("/{id}/records")
    public ApiResponse<Long> createRecord(@PathVariable("id") @Min(1) Long id,
                                          @RequestBody @Valid RecordCreateRequest request) {
        return ApiResponse.success(service.createRecord(id, request));
    }

    @PutMapping("/{id}/records/{recordId}")
    public ApiResponse<Void> updateRecord(@PathVariable("id") @Min(1) Long id,
                                          @PathVariable("recordId") @Min(1) Long recordId,
                                          @RequestBody JsonNode body) {
        service.updateRecord(id, recordId, body);
        return ApiResponse.success();
    }

    @PatchMapping("/{id}/records/{recordId}/activate")
    public ApiResponse<PatchSnapshotDTO> activateRecord(@PathVariable("id") @Min(1) Long id,
                                                        @PathVariable("recordId") @Min(1) Long recordId,
                                                        @RequestBody @Valid ActivateRecordRequest request) {
        return ApiResponse.success(service.activateRecord(id, recordId, request));
    }

    @PatchMapping("/{id}/records/{recordId}/exhaust")
    public ApiResponse<PatchSnapshotDTO> exhaustRecord(@PathVariable("id") @Min(1) Long id,
                                                       @PathVariable("recordId") @Min(1) Long recordId,
                                                       @RequestBody JsonNode body) {
        return ApiResponse.success(service.exhaustRecord(id, recordId, body));
    }

    @DeleteMapping("/{id}/records/{recordId}")
    public ApiResponse<Void> deleteRecord(@PathVariable("id") @Min(1) Long id,
                                          @PathVariable("recordId") @Min(1) Long recordId) {
        service.deleteRecord(id, recordId);
        return ApiResponse.success();
    }
}

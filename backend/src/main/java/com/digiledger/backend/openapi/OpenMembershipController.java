package com.digiledger.backend.openapi;

import com.digiledger.backend.common.ApiResponse;
import com.digiledger.backend.model.dto.membership.MembershipRequests.*;
import com.digiledger.backend.model.dto.membership.MembershipResponses.*;
import com.digiledger.backend.service.impl.MembershipCategoryService;
import com.digiledger.backend.service.impl.MembershipService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@Validated
@RequestMapping("/api/open/v1/memberships")
public class OpenMembershipController {
    private final MembershipService memberships;
    private final MembershipCategoryService categories;
    private final AgentInput input;
    private final ObjectMapper json;

    public OpenMembershipController(MembershipService memberships, MembershipCategoryService categories,
                                    AgentInput input, ObjectMapper json) {
        this.memberships = memberships;
        this.categories = categories;
        this.input = input;
        this.json = json;
    }

    @GetMapping
    public ApiResponse<PageDTO> list(
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "category_id", required = false) @Min(1) Long categoryId,
            @RequestParam(name = "billing_type", required = false) String billingType,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "renewal_intent", required = false) String renewalIntent,
            @RequestParam(name = "page", defaultValue = "1") @Min(1) @Max(1000000) int page,
            @RequestParam(name = "page_size", defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ApiResponse.success(memberships.list(keyword, categoryId, billingType, status, null, renewalIntent,
                null, null, null, false, false, null, null, page, pageSize));
    }

    @GetMapping("/categories")
    public ApiResponse<List<CategoryDTO>> categories() {
        return ApiResponse.success(categories.list(false));
    }

    @GetMapping("/expiring")
    public ApiResponse<ExpiringResponseDTO> expiring(
            @RequestParam(name = "within_days", required = false) @Min(1) @Max(365) Integer withinDays,
            @RequestParam(name = "include_overdue", defaultValue = "true") boolean includeOverdue,
            @RequestParam(name = "include_muted", defaultValue = "false") boolean includeMuted,
            @RequestParam(name = "limit", defaultValue = "20") @Min(1) @Max(100) int limit) {
        return ApiResponse.success(memberships.expiring(withinDays, includeOverdue, includeMuted, limit));
    }

    @GetMapping("/summary")
    public ApiResponse<SummaryDTO> summary(
            @RequestParam(name = "date_from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "date_to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "category_id", required = false) @Min(1) Long categoryId,
            @RequestParam(name = "billing_type", required = false) String billingType,
            @RequestParam(name = "granularity", defaultValue = "month") String granularity) {
        return ApiResponse.success(memberships.summary(from, to, categoryId, billingType, granularity));
    }

    @GetMapping("/{id}")
    public ApiResponse<DetailDTO> detail(@PathVariable("id") @Min(1) long id) {
        return ApiResponse.success(memberships.detail(id));
    }

    @PostMapping
    public ApiResponse<Long> create(@RequestBody ObjectNode body) {
        return ApiResponse.success(memberships.create(request(body, "MembershipCreate", MembershipCreateRequest.class)));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> update(@PathVariable("id") @Min(1) long id, @RequestBody ObjectNode body) {
        memberships.update(id, checked(body, "MembershipPatch"));
        return ApiResponse.success();
    }

    @PatchMapping("/{id}/intent")
    public ApiResponse<PatchSnapshotDTO> intent(@PathVariable("id") @Min(1) long id, @RequestBody ObjectNode body) {
        return ApiResponse.success(memberships.updateIntent(id, request(body, "MembershipIntent", IntentRequest.class)));
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<PatchSnapshotDTO> status(@PathVariable("id") @Min(1) long id, @RequestBody ObjectNode body) {
        return ApiResponse.success(memberships.updateStatus(id, request(body, "MembershipStatusChange", StatusRequest.class)));
    }

    @PatchMapping("/{id}/balance")
    public ApiResponse<PatchSnapshotDTO> balance(@PathVariable("id") @Min(1) long id, @RequestBody ObjectNode body) {
        return ApiResponse.success(memberships.updateBalance(id, request(body, "MembershipBalanceChange", BalanceRequest.class)));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable("id") @Min(1) long id) {
        memberships.delete(id);
        return ApiResponse.success();
    }

    @PostMapping("/{id}/records")
    public ApiResponse<Long> createRecord(@PathVariable("id") @Min(1) long id, @RequestBody ObjectNode body) {
        return ApiResponse.success(memberships.createRecord(id, request(body, "MembershipRecordCreate", RecordCreateRequest.class)));
    }

    @PutMapping("/{id}/records/{record_id}")
    public ApiResponse<Void> updateRecord(@PathVariable("id") @Min(1) long id,
                                          @PathVariable("record_id") @Min(1) long recordId, @RequestBody ObjectNode body) {
        memberships.updateRecord(id, recordId, checked(body, "MembershipRecordPatch"));
        return ApiResponse.success();
    }

    @PatchMapping("/{id}/records/{record_id}/activate")
    public ApiResponse<PatchSnapshotDTO> activate(
            @PathVariable("id") @Min(1) long id, @PathVariable("record_id") @Min(1) long recordId, @RequestBody ObjectNode body) {
        return ApiResponse.success(memberships.activateRecord(id, recordId, request(body, "MembershipActivation", ActivateRecordRequest.class)));
    }

    @PatchMapping("/{id}/records/{record_id}/exhaust")
    public ApiResponse<PatchSnapshotDTO> exhaust(
            @PathVariable("id") @Min(1) long id, @PathVariable("record_id") @Min(1) long recordId, @RequestBody ObjectNode body) {
        return ApiResponse.success(memberships.exhaustRecord(id, recordId, checked(body, "MembershipExhaust")));
    }

    @DeleteMapping("/{id}/records/{record_id}")
    public ApiResponse<Void> deleteRecord(@PathVariable("id") @Min(1) long id,
                                          @PathVariable("record_id") @Min(1) long recordId) {
        memberships.deleteRecord(id, recordId);
        return ApiResponse.success();
    }

    private ObjectNode checked(ObjectNode body, String schema) {
        input.validate(body, input.schema(schema), "body");
        return body;
    }

    private <T> T request(ObjectNode body, String schema, Class<T> type) {
        return json.convertValue(checked(body, schema), type);
    }
}

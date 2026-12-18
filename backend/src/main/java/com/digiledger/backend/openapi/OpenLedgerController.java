package com.digiledger.backend.openapi;

import com.digiledger.backend.common.ApiResponse;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.model.dto.asset.AssetPredecessorDTO;
import com.digiledger.backend.model.dto.asset.SaleDTO;
import com.digiledger.backend.model.dto.dashboard.DashboardSpendingDTO;
import com.digiledger.backend.model.dto.dashboard.DashboardSummaryDTO;
import com.digiledger.backend.model.dto.upgrade.EquipUpgradeRouteDTO;
import com.digiledger.backend.model.dto.upgrade.UpgradeRouteGraphDTO;
import com.digiledger.backend.model.dto.wishlist.WishlistDTO;
import com.digiledger.backend.model.dto.wishlist.WishlistPriceHistoryDTO;
import com.digiledger.backend.service.AssetService;
import com.digiledger.backend.service.DashboardService;
import com.digiledger.backend.service.EquipUpgradeService;
import com.digiledger.backend.service.WishlistService;
import com.digiledger.backend.service.impl.DashboardSpendingService;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.LocalDate;
import java.util.List;

@RestController
@Validated
@RequestMapping("/api/open/v1")
public class OpenLedgerController {
    private final AssetService assets;
    private final DashboardService dashboard;
    private final DashboardSpendingService spending;
    private final WishlistService wishlist;
    private final EquipUpgradeService routes;
    private final OpenRecordService records;

    public OpenLedgerController(AssetService assets, DashboardService dashboard, DashboardSpendingService spending,
                                WishlistService wishlist, EquipUpgradeService routes, OpenRecordService records) {
        this.assets = assets;
        this.dashboard = dashboard;
        this.spending = spending;
        this.wishlist = wishlist;
        this.routes = routes;
        this.records = records;
    }

    @GetMapping("/assets/predecessor-options")
    public ApiResponse<List<AssetPredecessorDTO>> predecessorOptions(
            @RequestParam(name = "category_id", required = false) @Min(1) Long categoryId,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "exclude_id", required = false) @Min(1) Long excludeId) {
        return ApiResponse.success(assets.predecessorOptions(categoryId, keyword, excludeId));
    }

    @GetMapping("/dashboard/summary")
    public ApiResponse<DashboardSummaryDTO> summary() {
        return ApiResponse.success(dashboard.getSummary());
    }

    @GetMapping("/dashboard/spending")
    public ApiResponse<DashboardSpendingDTO> spending(
            @RequestParam(name = "date_from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(name = "date_to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(name = "category_id", required = false) @Min(1) Long categoryId,
            @RequestParam(name = "type", required = false) String type,
            @RequestParam(name = "platform_id", required = false) @Min(1) Long platformId,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "page", defaultValue = "1") @Min(1) @Max(1000000) int page,
            @RequestParam(name = "page_size", defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ApiResponse.success(spending.getSpending(dateFrom, dateTo, categoryId, type, platformId, keyword, page, pageSize));
    }

    @PostMapping("/assets/{id}/purchases")
    public ApiResponse<Long> createPurchase(@PathVariable("id") @Min(1) long id, @RequestBody ObjectNode body) {
        return ApiResponse.success(records.createPurchase(id, body));
    }

    @PatchMapping("/assets/{id}/purchases/{purchase_id}")
    public ApiResponse<Void> patchPurchase(@PathVariable("id") @Min(1) long id,
            @PathVariable("purchase_id") @Min(1) long purchaseId, @RequestBody ObjectNode patch) {
        records.patchPurchase(id, purchaseId, patch);
        return ApiResponse.success();
    }

    @DeleteMapping("/assets/{id}/purchases/{purchase_id}")
    public ApiResponse<Void> deletePurchase(@PathVariable("id") @Min(1) long id, @PathVariable("purchase_id") @Min(1) long purchaseId) {
        records.deletePurchase(id, purchaseId);
        return ApiResponse.success();
    }

    @PostMapping("/assets/{id}/sales")
    public ApiResponse<SaleDTO> createSale(@PathVariable("id") @Min(1) long id, @RequestBody ObjectNode body) {
        return ApiResponse.success(records.createSale(id, body));
    }

    @PatchMapping("/assets/{id}/sales/{sale_id}")
    public ApiResponse<SaleDTO> patchSale(@PathVariable("id") @Min(1) long id, @PathVariable("sale_id") @Min(1) long saleId,
            @RequestBody ObjectNode patch) {
        return ApiResponse.success(records.patchSale(id, saleId, patch));
    }

    @DeleteMapping("/assets/{id}/sales/{sale_id}")
    public ApiResponse<Void> deleteSale(@PathVariable("id") @Min(1) long id, @PathVariable("sale_id") @Min(1) long saleId) {
        assets.deleteSale(id, saleId);
        return ApiResponse.success();
    }

    @GetMapping("/wishlist")
    public ApiResponse<List<WishlistDTO>> wishlist(@RequestParam(name = "status", required = false) String status) {
        return ApiResponse.success(wishlist.listAll(status));
    }

    @GetMapping("/wishlist/{id}")
    public ApiResponse<WishlistDTO> wish(@PathVariable("id") @Min(1) long id) {
        return ApiResponse.success(wishlist.getById(id));
    }

    @GetMapping("/wishlist/{id}/price-history")
    public ApiResponse<List<WishlistPriceHistoryDTO>> priceHistory(@PathVariable("id") @Min(1) long id) {
        return ApiResponse.success(wishlist.getPriceHistory(id));
    }

    @PostMapping("/wishlist")
    public ApiResponse<Long> createWish(@RequestBody ObjectNode body) {
        return ApiResponse.success(records.createWishlist(body));
    }

    @PatchMapping("/wishlist/{id}")
    public ApiResponse<Void> patchWish(@PathVariable("id") @Min(1) long id, @RequestBody ObjectNode patch) {
        records.patchWishlist(id, patch);
        return ApiResponse.success();
    }

    @PatchMapping("/wishlist/{id}/price")
    public ApiResponse<Void> wishlistPrice(@PathVariable("id") @Min(1) long id, @RequestBody ObjectNode body) {
        records.updateWishlistPrice(id, body);
        return ApiResponse.success();
    }

    @PostMapping("/wishlist/{id}/purchase")
    public ApiResponse<Long> purchaseWish(
            @PathVariable("id") @Min(1) long id,
            @RequestBody ObjectNode body) {
        return ApiResponse.success(records.purchaseWish(id, body));
    }

    @PostMapping("/upgrade-routes/{id}/links")
    public ApiResponse<Long> addRouteLink(
            @PathVariable("id") @Min(1) long id,
            @RequestBody ObjectNode body) {
        return ApiResponse.success(records.addRouteLink(id, body));
    }

    @PatchMapping("/upgrade-routes/{id}/links/{link_id}/relation")
    public ApiResponse<Void> changeRelation(
            @PathVariable("id") @Min(1) long id,
            @PathVariable("link_id") @Min(1) long link_id,
            @RequestBody ObjectNode body) {
        records.changeRelation(id, link_id, body);
        return ApiResponse.success(null);
    }

    @PatchMapping("/upgrade-routes/{id}/nodes/{node_id}/predecessor")
    public ApiResponse<Void> changePredecessor(
            @PathVariable("id") @Min(1) long id,
            @PathVariable("node_id") @Min(1) long node_id,
            @RequestBody ObjectNode body) {
        records.changePredecessor(id, node_id, body);
        return ApiResponse.success(null);
    }

    @GetMapping("/upgrade-routes")
    public ApiResponse<List<EquipUpgradeRouteDTO>> routes() {
        return ApiResponse.success(routes.listRoutes());
    }

    @GetMapping("/upgrade-routes/{id}/graph")
    public ApiResponse<UpgradeRouteGraphDTO> graph(@PathVariable("id") @Min(1) long id) {
        return ApiResponse.success(routes.getRouteGraph(id));
    }

    @PostMapping("/upgrade-routes")
    public ApiResponse<Long> createRoute(@RequestBody ObjectNode body) {
        return ApiResponse.success(records.createRoute(body));
    }

    @PutMapping("/upgrade-routes/{id}")
    public ApiResponse<Void> updateRoute(@PathVariable("id") @Min(1) long id, @RequestBody ObjectNode body) {
        records.updateRoute(id, body);
        return ApiResponse.success();
    }

    @DeleteMapping("/upgrade-routes/{id}")
    public ApiResponse<Void> deleteRoute(@PathVariable("id") @Min(1) long id) {
        records.deleteRoute(id);
        return ApiResponse.success();
    }

    @PostMapping("/upgrade-routes/{id}/nodes")
    public ApiResponse<Long> addNode(@PathVariable("id") @Min(1) long id, @RequestBody ObjectNode body) {
        return ApiResponse.success(records.addNode(id, body));
    }

    @PutMapping("/upgrade-routes/{id}/nodes/{node_id}")
    public ApiResponse<Void> updateNode(@PathVariable("id") @Min(1) long id,
                                        @PathVariable("node_id") @Min(1) long nodeId,
                                        @RequestBody ObjectNode body) {
        records.updateNode(id, nodeId, body);
        return ApiResponse.success();
    }

    @DeleteMapping("/upgrade-routes/{id}/nodes/{node_id}")
    public ApiResponse<Void> deleteNode(@PathVariable("id") @Min(1) long id,
                                        @PathVariable("node_id") @Min(1) long nodeId,
                                        @RequestParam(name = "reconnect", defaultValue = "false") boolean reconnect) {
        records.deleteNode(id, nodeId, reconnect);
        return ApiResponse.success();
    }

    @DeleteMapping("/upgrade-routes/{id}/links/{link_id}")
    public ApiResponse<Void> deleteLink(@PathVariable("id") @Min(1) long id,
                                        @PathVariable("link_id") @Min(1) long linkId) {
        records.deleteLink(id, linkId);
        return ApiResponse.success();
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ApiResponse<Void> invalidInput() {
        return ApiResponse.failure(ErrorCode.VALIDATION_ERROR, "JSON 请求或参数类型无效");
    }
}

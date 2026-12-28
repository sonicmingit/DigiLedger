package com.digiledger.backend.openapi;

import com.digiledger.backend.model.dto.asset.AssetCreateRequest;
import com.digiledger.backend.model.dto.asset.AssetBatchUpdateRequest;
import com.digiledger.backend.model.dto.membership.MembershipRequests.*;
import com.digiledger.backend.service.AssetService;
import com.digiledger.backend.service.DashboardService;
import com.digiledger.backend.service.DictService;
import com.digiledger.backend.service.EquipUpgradeService;
import com.digiledger.backend.service.WishlistService;
import com.digiledger.backend.service.impl.CoverSuggestionService;
import com.digiledger.backend.service.impl.DashboardSpendingService;
import com.digiledger.backend.service.impl.MembershipCategoryService;
import com.digiledger.backend.service.impl.MembershipService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** MCP tool declarations use the same request schemas and services as the public API. */
@Service
public class McpToolService {
    private final ObjectMapper json;
    private final AgentInput input;
    private final Map<String, Tool> tools = new LinkedHashMap<>();

    public McpToolService(AssetService assets, DictService dictionaries, OpenAssetService edits,
                          OpenRecordService records, DashboardService dashboard, DashboardSpendingService spending,
                          WishlistService wishlist, EquipUpgradeService routes, OpenImageService images,
                          IntakeReviewService reviews, CoverSuggestionService suggestions, CoverPreviewService covers,
                          MembershipService memberships, MembershipCategoryService membershipCategories,
                          ObjectMapper json, AgentInput input, Validator validator) {
        this.json = json;
        this.input = input;

        ObjectNode filters = input.parameters("/assets", "get");
        filters.withObject("/properties").set("tag_ids", json.createObjectNode().put("type", "array")
                .set("items", json.createObjectNode().put("type", "integer").put("minimum", 1)));
        read("list_assets", "分页查询物品，可筛选和排序。按 total 继续分页。", filters,
                args -> assets.pageAssets(string(args, "status"), string(args, "keyword"),
                        optionalId(args, "category_id"), optionalId(args, "brand_id"), optionalId(args, "platform_id"),
                        ids(args.get("tag_ids")), page(args), pageSize(args),
                        args.path("sort_by").asText("purchaseDate"), args.path("sort_order").asText("desc")));
        read("inspect_assets", "批量查重、检查缺主购、出售、质保、封面、规格和链接。可传名称、型号或完整序列号。按 nextAfterId 续查，修改前读取详情。",
                input.parameters("/assets/inspect", "get"), args -> reviews.inspect(string(args, "keyword"),
                        args.path("after_id").asLong(0), args.path("page_size").asInt(50)));
        var id = input.parameters("/assets/{id}", "get");
        read("get_asset", "查询物品详情，包含购买、出售、标签和成本。", id,
                args -> assets.getAssetDetail(number(args, "id")));
        read("get_asset_image", "读取封面、主图或交易原图。gallery 按物品 imageUrls 的零基索引读取；购买、出售须给 record_id。",
                input.parameters("/assets/{id}/image", "get"),
                args -> images.assetImage(assets.getAssetDetail(number(args, "id")), args.path("kind").asText("cover"),
                        optionalId(args, "record_id"), args.path("index").asInt(0)));
        write("create_asset", "确认后新增物品。先查重、核对分类，在 purchases 里携带一条 PRIMARY 主购及真实日期和实付金额。配置规格推荐用 specItems 参数列表，备注 notes 支持 Markdown。", input.schema("AssetCreate"), args -> {
            AssetCreateRequest request = json.convertValue(args, AssetCreateRequest.class);
            var violations = validator.validate(request);
            if (!violations.isEmpty()) throw new ConstraintViolationException(violations);
            return Map.of("id", assets.createAsset(request));
        });
        write("update_asset", "局部编辑主档。null 清空可空字段，[] 清空集合。imageUrls 替换主图组，coverImageUrl 可指定组内封面。配置规格推荐传 specItems。已丢弃状态会清理出售记录。",
                withBody("/assets/{id}", "patch", "patch", "AssetPatch"),
                args -> done(() -> edits.patch(number(args, "id"), body(args, "patch"))));
        write("batch_update_assets", "确认物品 ID、目标状态、分类及增删标签后批量修改。仅修改主档，成交请登记出售。",
                input.schema("AssetBatchUpdate"),
                args -> done(() -> assets.batchUpdateAssets(json.convertValue(args, AssetBatchUpdateRequest.class))));
        addMembershipTools(memberships, membershipCategories);
        write("delete_asset", "仅在用户明确要求删除时调用。沿用关联记录限制。", id,
                args -> done(() -> assets.deleteAsset(number(args, "id"))));
        read("list_categories", "查询分类树。", input.objectSchema(), args -> dictionaries.getCategoryTree());
        read("list_brands", "查询品牌字典。", input.objectSchema(), args -> dictionaries.listBrands());
        read("list_platforms", "查询购买和出售平台字典。", input.objectSchema(), args -> dictionaries.listPlatforms());
        read("list_tags", "查询标签树。", input.objectSchema(), args -> dictionaries.getTagTree());

        read("list_predecessor_options", "按同分类和关键词查询可关联的上代物品。",
                input.parameters("/assets/predecessor-options", "get"),
                args -> assets.predecessorOptions(optionalId(args, "category_id"), string(args, "keyword"), optionalId(args, "exclude_id")));
        read("get_dashboard_summary", "查询资产总览、状态分布和价值趋势。", input.objectSchema(), args -> dashboard.getSummary());
        read("get_spending", "查询购买支出和趋势。聚合覆盖全部命中记录，records.items 按页返回。",
                input.parameters("/dashboard/spending", "get"),
                args -> spending.getSpending(date(args, "date_from"), date(args, "date_to"), optionalId(args, "category_id"),
                        string(args, "type"), optionalId(args, "platform_id"), string(args, "keyword"), page(args), pageSize(args)));

        String buy = "/assets/{id}/purchases";
        String sale = "/assets/{id}/sales";
        write("create_purchase", "给已有物品新增主购、配件或服务记录。使用真实购买日期和金额。",
                withBody(buy, "post", "purchase", "PurchaseRecordCreate"),
                args -> Map.of("id", records.createPurchase(number(args, "id"), body(args, "purchase"))));
        write("update_purchase", "局部修改购买记录。先用 get_asset 确认物品和购买记录 ID。",
                withBody(buy + "/{purchase_id}", "patch", "patch", "PurchaseRecordPatch"),
                args -> done(() -> records.patchPurchase(number(args, "id"), number(args, "purchase_id"), body(args, "patch"))));
        write("delete_purchase", "删除用户指定的购买记录。关联了配件出售的购买记录不能直接删除。",
                input.parameters(buy + "/{purchase_id}", "delete"),
                args -> done(() -> records.deletePurchase(number(args, "id"), number(args, "purchase_id"))));
        write("create_sale", "记录成交并同步状态。已出售但缺整机明细时可补录一次，已有明细用 update_sale。配件出售填写 purchaseId。",
                withBody(sale, "post", "sale", "SaleRecordCreate"),
                args -> records.createSale(number(args, "id"), body(args, "sale")));
        write("update_sale", "局部修改一条出售记录，并重新计算出售净收入和物品状态。",
                withBody(sale + "/{sale_id}", "patch", "patch", "SaleRecordPatch"),
                args -> records.patchSale(number(args, "id"), number(args, "sale_id"), body(args, "patch")));
        write("delete_sale", "删除用户指定的出售记录，并重新计算物品状态。",
                input.parameters(sale + "/{sale_id}", "delete"),
                args -> done(() -> assets.deleteSale(number(args, "id"), number(args, "sale_id"))));

        read("list_wishlist", "查询心愿单，可按未购买或已购买筛选。",
                input.parameters("/wishlist", "get"), args -> wishlist.listAll(string(args, "status")));
        read("get_wishlist_item", "查询心愿详情、当前价和已关联物品。", id,
                args -> wishlist.getById(number(args, "id")));
        read("get_wishlist_price_history", "查询指定心愿的历史关注价。", id,
                args -> wishlist.getPriceHistory(number(args, "id")));
        write("create_wishlist_item", "新增心愿，可同时记录首次关注价。", input.schema("WishlistCreate"),
                args -> Map.of("id", records.createWishlist(args)));
        write("update_wishlist_item", "局部编辑心愿信息。关注价变更使用 record_wishlist_price。",
                withBody("/wishlist/{id}", "patch", "patch", "WishlistPatch"),
                args -> done(() -> records.patchWishlist(number(args, "id"), body(args, "patch"))));
        write("record_wishlist_price", "已购心愿也可记录关注价，较早采集的价格仅写入历史。超时后先检查价格历史。",
                withBody("/wishlist/{id}/price", "patch", "price", "WishlistPrice"),
                args -> done(() -> records.updateWishlistPrice(number(args, "id"), body(args, "price"))));

        read("list_upgrade_routes", "查询升级路线与预算、回收等摘要。", input.objectSchema(), args -> routes.listRoutes());
        read("get_upgrade_route_graph", "查询指定升级路线的节点、连线和实际、计划统计。", id,
                args -> routes.getRouteGraph(number(args, "id")));

        // 转换心愿比普通建档多一项约束，主购必须且只能有一条。
        var purchaseWish = withBody("/wishlist/{id}/purchase", "post", "asset", "AssetCreate");
        var wishAsset = purchaseWish.withObject("/properties/asset");
        wishAsset.withArray("required").add("purchases");
        var primary = wishAsset.withObject("/properties/purchases");
        primary.put("type", "array").put("minItems", 1).put("maxItems", 1);
        primary.withObject("/items/properties/type").putArray("enum").add("PRIMARY");
        write("purchase_wishlist_item", "确认心愿并转成物品。先查重并确认，仅提交一条 PRIMARY 主购。已关联时返回原物品 ID。",
                purchaseWish,
                args -> Map.of("id", records.purchaseWish(number(args, "id"), body(args, "asset"))));
        write("add_upgrade_link", "确认路线及两端节点后新增升级、并行或备选关系。",
                withBody("/upgrade-routes/{id}/links", "post", "link", "RouteLinkCreate"),
                args -> Map.of("id", records.addRouteLink(number(args, "id"), body(args, "link"))));
        write("change_upgrade_relation", "确认后在并行与备选间切换，保留原连线 ID。",
                withBody("/upgrade-routes/{id}/links/{link_id}/relation", "patch", "patch", "RouteRelation"),
                args -> done(() -> records.changeRelation(number(args, "id"), number(args, "link_id"), body(args, "patch"))));
        write("change_upgrade_predecessor", "先核对路线图并确认受影响的后续节点，再改接前代。",
                withBody("/upgrade-routes/{id}/nodes/{node_id}/predecessor", "patch", "patch", "RoutePredecessor"),
                args -> done(() -> records.changePredecessor(number(args, "id"), number(args, "node_id"), body(args, "patch"))));
        write("create_upgrade_route", "确认路线名称和类型后新建升级路线。可用 firstNode 同时挂接首个真实物品、心愿或计划节点，避免产生空路线。",
                withBody("/upgrade-routes", "post", "route", "RouteCreate"),
                args -> Map.of("id", records.createRoute(body(args, "route"))));
        write("update_upgrade_route", "修改路线名称、备注、计划年份、预算、类型或状态。主物品须已挂入该路线，归档路线需先恢复为进行中。",
                withBody("/upgrade-routes/{id}", "put", "route", "RouteUpdate"),
                args -> done(() -> records.updateRoute(number(args, "id"), body(args, "route"))));
        write("delete_upgrade_route", "删除用户明确指定的升级路线，节点和连线一并逻辑删除。",
                input.parameters("/upgrade-routes/{id}", "delete"),
                args -> done(() -> records.deleteRoute(number(args, "id"))));
        write("add_upgrade_node", "在锚点前、后或同级新增节点，并同时创建前后代或横向关系。",
                withBody("/upgrade-routes/{id}/nodes", "post", "node", "RouteNodeCreate"),
                args -> Map.of("id", records.addNode(number(args, "id"), body(args, "node"))));
        write("update_upgrade_node", "更新节点标签、备注、计划预算与预计回收等，保留原有连接和位置。需携带节点类型和来源，不能借此改接位置。",
                withBody("/upgrade-routes/{id}/nodes/{node_id}", "put", "node", "RouteNodeUpdate"),
                args -> done(() -> records.updateNode(number(args, "id"), number(args, "node_id"), body(args, "node"))));
        write("delete_upgrade_node", "删除指定节点及关联关系。唯一直接前代和后继时可选 reconnect 重连。",
                input.parameters("/upgrade-routes/{id}/nodes/{node_id}", "delete"),
                args -> done(() -> records.deleteNode(number(args, "id"), number(args, "node_id"), args.path("reconnect").asBoolean(false))));
        write("delete_upgrade_link", "删除指定升级关系并保留其余连线。",
                input.parameters("/upgrade-routes/{id}/links/{link_id}", "delete"),
                args -> done(() -> records.deleteLink(number(args, "id"), number(args, "link_id"))));

        read("search_cover_images", "按公开品牌、型号和颜色查已启用的搜图服务。仅传公开关键词，候选图需预览核对。",
                input.parameters("/images/cover-search", "get"), args -> suggestions.searchByKeyword(string(args, "query")));
        var preview = input.parameters("/images/cover-preview", "get");
        read("preview_cover", "预览 1:1 封面并返回 sha256。file_id 或公开图片 url 二选一。subject 为 0–1000 的左,上,右,下，省略时完整留白。",
                preview, args -> covers.preview(optionalId(args, "file_id"), string(args, "url"), string(args, "subject")));
        var save = preview.deepCopy();
        save.withObject("/properties").set("sha256", json.createObjectNode().put("type", "string")
                .put("minLength", 64).put("maxLength", 64));
        save.putArray("required").add("sha256");
        write("save_cover", "用户确认后传相同预览参数和 sha256 保存方图，返回 objectKey。另用 create_asset 或 update_asset 关联。",
                save, args -> covers.save(optionalId(args, "file_id"), string(args, "url"),
                        string(args, "subject"), string(args, "sha256")));
        read("search_mtphotos", "搜索已配置的 MT Photos 私有图库。支持关键词 KEYWORD 和语义 CLIP。",
                input.parameters("/images/mtphotos/search", "get"), args -> images.search(string(args, "query"),
                        args.path("mode").asText("KEYWORD"), page(args)));
        read("get_mtphotos_thumbnail", "预览 MT Photos 搜索结果。传入结果中的文件 ID，返回图片。",
                id, args -> images.thumbnail(number(args, "id")));
        write("import_mtphotos_image", "将选定的 MT Photos 缩略图保存到 DigiLedger，返回 objectKey，可作为 coverImageUrl。",
                id, args -> images.importPhoto(number(args, "id")));
        var upload = input.objectSchema();
        upload.withObject("/properties").set("content_base64", json.createObjectNode().put("type", "string")
                .put("minLength", 1).put("maxLength", 5592408)
                .put("description", "PNG、JPEG、WebP 或 GIF 文件的 Base64 内容，最多 4 MiB，不含 data URL 前缀"));
        upload.putArray("required").add("content_base64");
        write("upload_image", "上传图片到 DigiLedger，返回 objectKey。上传后可用 update_asset 设置封面。",
                upload, args -> images.uploadBase64(string(args, "content_base64")));
    }

    private ObjectNode withBody(String path, String method, String key, String schema) {
        var arguments = input.parameters(path, method);
        arguments.withObject("/properties").set(key, input.schema(schema));
        arguments.withArray("required").add(key);
        return arguments;
    }

    private void addMembershipTools(MembershipService memberships, MembershipCategoryService categories) {
        String base = "/memberships";
        String item = base + "/{id}";
        String ledger = item + "/records";
        String entry = ledger + "/{record_id}";
        read("list_memberships", "按名称、计费类型、状态或分类查询数字会员，按 total 翻页。",
                input.parameters(base, "get"),
                args -> memberships.list(string(args, "keyword"), optionalId(args, "category_id"),
                        string(args, "billing_type"), string(args, "status"), null, string(args, "renewal_intent"),
                        null, null, null, false, false, null, null, page(args), pageSize(args)));
        read("get_membership", "查询数字会员详情、续费意向、到期日及流水 ID。授权码仅显示掩码。",
                input.parameters(item, "get"), args -> memberships.detail(number(args, "id")));
        read("list_membership_categories", "查询数字会员分类，供筛选与建档使用。",
                input.objectSchema(), args -> categories.list(false));
        read("list_expiring_memberships", "查询到期提醒，默认含已逾期，可选择纳入已静音的会员。",
                input.parameters(base + "/expiring", "get"),
                args -> memberships.expiring(args.has("within_days") ? args.get("within_days").intValue() : null,
                        args.path("include_overdue").asBoolean(true), args.path("include_muted").asBoolean(false),
                        args.path("limit").asInt(20)));
        read("get_membership_summary", "按日期、分类或计费类型统计会员支出及趋势，金额以人民币汇总。",
                input.parameters(base + "/summary", "get"),
                args -> memberships.summary(date(args, "date_from"), date(args, "date_to"), optionalId(args, "category_id"),
                        string(args, "billing_type"), args.path("granularity").asText("month")));
        write("create_membership", "核对同名会员、计费类型和真实交易，可同时提交 initialRecord。重试沿用 clientRequestId。",
                input.schema("MembershipCreate"),
                args -> Map.of("id", memberships.create(json.convertValue(args, MembershipCreateRequest.class))));
        write("update_membership", "局部修改数字会员资料，可单独修正 currentExpireDate。续费意向与手动状态使用专用工具。",
                withBody(item, "put", "patch", "MembershipPatch"),
                args -> done(() -> memberships.update(number(args, "id"), body(args, "patch"))));
        write("set_membership_renewal_intent", "修改续费意向。开启自动续费会自动记账，待启用的周期流水与自动续费互斥。",
                withBody(item + "/intent", "patch", "intent", "MembershipIntent"),
                args -> memberships.updateIntent(number(args, "id"), json.convertValue(body(args, "intent"), IntentRequest.class)));
        write("set_membership_status", "标记停止或丢失，ACTIVE 恢复由系统推导状态。",
                withBody(item + "/status", "patch", "status", "MembershipStatusChange"),
                args -> memberships.updateStatus(number(args, "id"), json.convertValue(body(args, "status"), StatusRequest.class)));
        write("set_membership_balance", "手动修改充值会员剩余余额（CNY，最低 0）；归零时可选同时将进行中充值标记为今日用完。",
                withBody(item + "/balance", "patch", "balance", "MembershipBalanceChange"),
                args -> memberships.updateBalance(number(args, "id"), json.convertValue(body(args, "balance"), BalanceRequest.class)));
        write("delete_membership", "仅在用户明确要求时删除数字会员及其流水。调用前查详情。",
                input.parameters(item, "delete"), args -> done(() -> memberships.delete(number(args, "id"))));
        write("create_membership_record", "新增会员购买、续费、升级、充值或赠送流水。先核对到期日；重试沿用 clientRequestId。",
                withBody(ledger, "post", "record", "MembershipRecordCreate"),
                args -> Map.of("id", memberships.createRecord(number(args, "id"),
                        json.convertValue(body(args, "record"), RecordCreateRequest.class))));
        write("update_membership_record", "局部修正流水。核实会员 ID 和流水 ID；待启用流水使用专用启用工具。",
                withBody(entry, "put", "patch", "MembershipRecordPatch"),
                args -> done(() -> memberships.updateRecord(number(args, "id"), number(args, "record_id"), body(args, "patch"))));
        write("activate_membership_record", "单向启用待生效的周期流水并更新到期日。先确认启用日期、周期与当前到期日。",
                withBody(entry + "/activate", "patch", "activation", "MembershipActivation"),
                args -> memberships.activateRecord(number(args, "id"), number(args, "record_id"),
                        json.convertValue(body(args, "activation"), ActivateRecordRequest.class)));
        write("exhaust_membership_record", "标记充值会员的首购或充值额度已用完并自动扣减余额（可同时传入 remainingBalance 微调）；exhaustedDate 显式为 null 时撤销标记。",
                withBody(entry + "/exhaust", "patch", "patch", "MembershipExhaust"),
                args -> memberships.exhaustRecord(number(args, "id"), number(args, "record_id"), body(args, "patch")));
        write("delete_membership_record", "仅在用户明确要求时删除指定会员流水。删除后回读到期日。",
                input.parameters(entry, "delete"),
                args -> done(() -> memberships.deleteRecord(number(args, "id"), number(args, "record_id"))));
    }

    private void read(String name, String description, ObjectNode schema, Function<ObjectNode, Object> execute) {
        add(name, description, schema, false, execute);
    }

    private void write(String name, String description, ObjectNode schema, Function<ObjectNode, Object> execute) {
        add(name, description, schema, true, execute);
    }

    private void add(String name, String description, ObjectNode schema, boolean write, Function<ObjectNode, Object> execute) {
        var definition = json.createObjectNode().put("name", name).put("description", description);
        definition.set("inputSchema", schema);
        definition.putObject("annotations").put("readOnlyHint", !write).put("destructiveHint", write)
                .put("idempotentHint", !write).put("openWorldHint", name.contains("mtphotos") || name.contains("cover"));
        tools.put(name, new Tool(definition, write, execute));
    }

    public List<ObjectNode> list(boolean allowWrite) {
        return tools.values().stream().filter(tool -> allowWrite || !tool.write())
                .map(tool -> tool.definition().deepCopy()).toList();
    }

    public boolean contains(String name) { return tools.containsKey(name); }

    public boolean isWrite(String name) { return tools.get(name).write(); }

    public Object call(String name, ObjectNode arguments) {
        var tool = tools.get(name);
        input.validate(arguments, tool.definition().path("inputSchema"), "arguments");
        return tool.execute().apply(arguments);
    }

    private static ObjectNode body(ObjectNode args, String key) { return (ObjectNode) args.get(key); }
    private static String string(ObjectNode args, String key) { return args.path(key).textValue(); }
    private static long number(ObjectNode args, String key) { return args.path(key).longValue(); }
    private static Long optionalId(ObjectNode args, String key) { return args.has(key) ? number(args, key) : null; }
    private static LocalDate date(ObjectNode args, String key) { return args.has(key) ? LocalDate.parse(string(args, key)) : null; }
    private static int page(ObjectNode args) { return args.path("page").asInt(1); }
    private static int pageSize(ObjectNode args) { return args.path("page_size").asInt(20); }

    private static List<Long> ids(JsonNode node) {
        if (node == null) return null;
        List<Long> result = new ArrayList<>();
        node.forEach(id -> result.add(id.longValue()));
        return result;
    }

    private static Map<String, Boolean> done(Runnable action) {
        action.run();
        return Map.of("success", true);
    }

    private record Tool(ObjectNode definition, boolean write, Function<ObjectNode, Object> execute) {}
}

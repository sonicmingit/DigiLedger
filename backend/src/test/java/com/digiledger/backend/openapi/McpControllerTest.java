package com.digiledger.backend.openapi;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.integration.mtphotos.MtPhotosThumbnail;
import com.digiledger.backend.mapper.OpenApiAccessMapper;
import com.digiledger.backend.model.dto.asset.AssetPageDTO;
import com.digiledger.backend.service.AssetService;
import com.digiledger.backend.service.impl.CoverSuggestionService;
import com.digiledger.backend.service.DictService;
import com.digiledger.backend.service.DashboardService;
import com.digiledger.backend.service.EquipUpgradeService;
import com.digiledger.backend.service.WishlistService;
import com.digiledger.backend.service.impl.DashboardSpendingService;
import com.digiledger.backend.service.impl.MembershipCategoryService;
import com.digiledger.backend.service.impl.MembershipService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(McpController.class)
@Import({McpToolService.class, OpenApiAccessService.class, AgentInput.class})
class McpControllerTest {
    @MockBean IntakeReviewService reviews;
    @MockBean CoverSuggestionService suggestions;
    @MockBean CoverPreviewService covers;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired OpenApiAccessService access;
    @MockBean OpenApiAccessMapper mapper;
    @MockBean AssetService assets;
    @MockBean DictService dictionaries;
    @MockBean OpenAssetService edits;
    @MockBean OpenRecordService records;
    @MockBean OpenImageService images;
    @MockBean DashboardService dashboard;
    @MockBean DashboardSpendingService spending;
    @MockBean WishlistService wishlist;
    @MockBean EquipUpgradeService routes;
    @MockBean MembershipService memberships;
    @MockBean MembershipCategoryService membershipCategories;
    private OpenApiAccess settings;

    @BeforeEach void configure() {
        settings = new OpenApiAccess(); settings.setEnabled(true);
        settings.setTokenHash(OpenApiAccessService.hash("test-token"));
        when(mapper.get()).thenReturn(settings);
    }

    private ResultActions rpc(String body) throws Exception {
        return mvc.perform(post(McpController.PATH).header("Authorization", "Bearer test-token")
                .contentType("application/json").accept("application/json", "text/event-stream").content(body));
    }
    private ResultActions call(String tool, String args) throws Exception {
        return rpc("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":{\"name\":\"" + tool + "\",\"arguments\":" + args + "}}");
    }

    @Test void initializeNegotiatesVersionsAndDeclaresTools() throws Exception {
        for (String version : List.of("2025-03-26", "2025-06-18", "2025-11-25", "future")) {
            rpc(json.writeValueAsString(Map.of("jsonrpc", "2.0", "id", "init", "method", "initialize", "params",
                            Map.of("protocolVersion", version, "capabilities", Map.of(), "clientInfo", Map.of("name", "test", "version", "1")))))
                    .andExpect(status().isOk()).andExpect(content().contentTypeCompatibleWith("application/json"))
                    .andExpect(jsonPath("$.id").value("init"))
                    .andExpect(jsonPath("$.result.protocolVersion").value(version.equals("future") ? "2025-11-25" : version))
                    .andExpect(jsonPath("$.result.capabilities.tools").isMap())
                    .andExpect(header().string("Cache-Control", "no-store"));
        }
    }

    @Test void sameTokenAndEnabledFlagProtectAllTransportMethods() throws Exception {
        mvc.perform(post(McpController.PATH).contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized()).andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.error.code").value(-32000));
        mvc.perform(get(McpController.PATH).header("Authorization", "Bearer wrong")).andExpect(status().isUnauthorized());
        settings.setEnabled(false);
        rpc("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}").andExpect(status().isForbidden());
        verifyNoInteractions(assets, dictionaries, edits);
    }

    @Test void protectsBatchEditsAndValidatesMembershipWrites() throws Exception {
        String batch = """
                {"assetIds":[1,2],"addTagIds":[3]}
                """;
        call("batch_update_assets", batch).andExpect(jsonPath("$.result.isError").value(true));
        call("create_membership_record", "{}").andExpect(jsonPath("$.result.isError").value(true));
        verifyNoInteractions(assets, memberships);

        settings.setAllowWrite(true);
        call("batch_update_assets", batch).andExpect(jsonPath("$.result.isError").value(false));
        verify(assets).batchUpdateAssets(argThat(r -> r.getAssetIds().equals(List.of(1L, 2L))
                && r.getAddTagIds().equals(List.of(3L))));
        call("create_membership", """
                {"name":"测试会员","billingType":"RECURRING","licenseKey":"placeholder"}
                """).andExpect(jsonPath("$.result.isError").value(true));
        verifyNoInteractions(memberships);

        when(memberships.createRecord(eq(4L), any())).thenReturn(11L);
        call("create_membership_record", """
                {"id":4,"record":{"recordType":"RENEWAL","isEnabled":false,"purchaseDate":"2026-12-23","clientRequestId":"test"}}
                """).andExpect(jsonPath("$.result.isError").value(false));
        verify(memberships).createRecord(eq(4L), argThat(record ->
                Boolean.FALSE.equals(record.isEnabled()) && "test".equals(record.clientRequestId())));
    }

    @Test void reviewAndCoverToolsSeparatePreviewsFromWrites() throws Exception {
        when(reviews.inspect("camera", 0L, 50)).thenReturn(new IntakeReviewService.Page(List.of(), null));
        call("inspect_assets", "{\"keyword\":\"camera\"}").andExpect(jsonPath("$.result.isError").value(false));
        verify(reviews).inspect("camera", 0L, 50);
        call("inspect_assets", "{\"page_size\":101}").andExpect(jsonPath("$.result.isError").value(true));
        call("search_cover_images", "{\"query\":\"camera\"}").andExpect(jsonPath("$.result.isError").value(false));
        verify(suggestions).searchByKeyword("camera");
        String hash = "a".repeat(64);
        when(covers.preview(7L, null, null)).thenReturn(new CoverPreviewService.Preview(new byte[]{1, 2}, hash));
        call("preview_cover", "{\"file_id\":7}").andExpect(jsonPath("$.result.content[0].type").value("image"))
                .andExpect(jsonPath("$.result.content[1].text").value("sha256=" + hash));
        String args = "{\"file_id\":7,\"sha256\":\"" + hash + "\"}";
        call("save_cover", args).andExpect(jsonPath("$.result.isError").value(true));
        verify(covers, never()).save(any(), any(), any(), any());
        settings.setAllowWrite(true);
        call("save_cover", args).andExpect(jsonPath("$.result.isError").value(false));
        verify(covers).save(7L, null, null, hash);
    }

    @Test void readOnlyCanDiscoverAndQueryButCannotExecuteHiddenWrites() throws Exception {
        rpc("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}")
                .andExpect(jsonPath("$.result.tools.length()").value(25))
                .andExpect(jsonPath("$.result.tools[0].annotations.readOnlyHint").value(true));
        when(assets.pageAssets(null, "camera", 3L, null, null, List.of(2L), 2, 10, "purchaseDate", "desc"))
                .thenReturn(new AssetPageDTO(List.of(), 15, 2, 10));
        String response = call("list_assets", "{\"keyword\":\"camera\",\"category_id\":3,\"tag_ids\":[2],\"page\":2,\"page_size\":10}")
                .andExpect(jsonPath("$.result.isError").value(false)).andReturn().getResponse().getContentAsString();
        JsonNode data = json.readTree(json.readTree(response).at("/result/content/0/text").asText());
        assertEquals(15, data.path("total").asInt());
        for (String name : List.of("create_asset", "update_asset", "delete_asset", "create_purchase", "update_purchase",
                "delete_purchase", "create_sale", "update_sale", "delete_sale", "create_wishlist_item",
                "update_wishlist_item", "record_wishlist_price",
                "purchase_wishlist_item", "create_upgrade_route", "update_upgrade_route", "delete_upgrade_route",
                "add_upgrade_node", "update_upgrade_node", "delete_upgrade_node",
                "add_upgrade_link", "change_upgrade_relation", "change_upgrade_predecessor", "delete_upgrade_link",
                 "upload_image", "import_mtphotos_image", "save_cover")) {
            call(name, "{}").andExpect(status().isOk()).andExpect(jsonPath("$.result.isError").value(true));
        }
        verify(assets, never()).createAsset(any()); verify(assets, never()).deleteAsset(any()); verifyNoInteractions(edits);
        verifyNoInteractions(records, images);
    }

    @Test void writeToolsReuseServicesAndPatchPreservesSubmittedFields() throws Exception {
        settings.setAllowWrite(true);
        rpc("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}").andExpect(jsonPath("$.result.tools.length()").value(62));
        when(assets.createAsset(any())).thenReturn(42L);
        call("create_asset", "{\"name\":\"camera\",\"categoryId\":3,\"status\":\"使用中\",\"purchases\":[{\"type\":\"PRIMARY\",\"price\":100,\"purchaseDate\":\"2026-10-09\"}]}")
                .andExpect(jsonPath("$.result.isError").value(false));
        verify(assets).createAsset(argThat(asset -> asset.getPurchases().size() == 1 && asset.getCategoryId() == 3));
        call("update_asset", "{\"id\":42,\"patch\":{\"notes\":null,\"tagIds\":[]}}")
                .andExpect(jsonPath("$.result.isError").value(false));
        verify(edits).patch(eq(42L), argThat(patch -> patch.size() == 2 && patch.get("notes").isNull() && patch.get("tagIds").isEmpty()));
        call("delete_asset", "{\"id\":42}").andExpect(jsonPath("$.result.isError").value(false));
        verify(assets).deleteAsset(42L);
    }

    @Test void purchaseAndTopologyToolsValidateAndDispatch() throws Exception {
        settings.setAllowWrite(true);
        call("purchase_wishlist_item", """
                {"id":8,"asset":{"name":"相机","categoryId":3,"status":"使用中","purchases":[]}}
                """).andExpect(jsonPath("$.result.isError").value(true));
        when(records.purchaseWish(eq(8L), any())).thenReturn(42L);
        call("purchase_wishlist_item", """
                {"id":8,"asset":{"name":"相机","categoryId":3,"status":"使用中",
                "purchases":[{"type":"PRIMARY","price":100,"purchaseDate":"2026-10-09"}]}}
                """).andExpect(jsonPath("$.result.isError").value(false));
        verify(records).purchaseWish(eq(8L), any());
        when(records.addRouteLink(eq(1L), any())).thenReturn(9L);
        call("add_upgrade_link", """
                {"id":1,"link":{"fromNodeId":3,"toNodeId":5,"relationType":"PARALLEL"}}
                """).andExpect(jsonPath("$.result.isError").value(false));
        call("change_upgrade_relation", """
                {"id":1,"link_id":9,"patch":{"relationType":"SEQUENCE"}}
                """).andExpect(jsonPath("$.result.isError").value(true));
        call("change_upgrade_relation", """
                {"id":1,"link_id":9,"patch":{"relationType":"ALTERNATIVE"}}
                """).andExpect(jsonPath("$.result.isError").value(false));
        verify(records).changeRelation(eq(1L), eq(9L), any());
        call("change_upgrade_predecessor", """
                {"id":1,"node_id":5,"patch":{"predecessorNodeId":3,"insert":false}}
                """).andExpect(jsonPath("$.result.isError").value(false));
        verify(records).changePredecessor(eq(1L), eq(5L), any());
    }

    @Test void routeMapToolsCreateAndEditRoutesNodesAndLinks() throws Exception {
        settings.setAllowWrite(true);
        call("create_upgrade_route", "{\"route\":{}}").andExpect(jsonPath("$.result.isError").value(true));
        verifyNoInteractions(records);
        when(records.createRoute(any())).thenReturn(1L);
        call("create_upgrade_route", """
                {"route":{"name":"相机升级线","routeType":"ACTUAL","firstNode":{"nodeType":"ASSET","assetId":3}}}
                """).andExpect(jsonPath("$.result.isError").value(false));
        verify(records).createRoute(argThat(route -> "相机升级线".equals(route.path("name").asText()) && route.has("firstNode")));
        call("update_upgrade_route", """
                {"id":1,"route":{"name":"相机升级线","annualBudget":50000}}
                """).andExpect(jsonPath("$.result.isError").value(false));
        verify(records).updateRoute(eq(1L), any());
        call("delete_upgrade_route", "{\"id\":1}").andExpect(jsonPath("$.result.isError").value(false));
        verify(records).deleteRoute(1L);
        when(records.addNode(eq(1L), any())).thenReturn(5L);
        call("add_upgrade_node", """
                {"id":1,"node":{"nodeType":"ASSET","assetId":5,"anchorNodeId":3,"position":"AFTER"}}
                """).andExpect(jsonPath("$.result.isError").value(false));
        verify(records).addNode(eq(1L), any());
        call("update_upgrade_node", """
                {"id":1,"node_id":5,"node":{"nodeType":"ASSET","assetId":5,"label":"主力机"}}
                """).andExpect(jsonPath("$.result.isError").value(false));
        verify(records).updateNode(eq(1L), eq(5L), any());
        call("delete_upgrade_node", "{\"id\":1,\"node_id\":5,\"reconnect\":true}")
                .andExpect(jsonPath("$.result.isError").value(false));
        verify(records).deleteNode(1L, 5L, true);
        call("delete_upgrade_link", "{\"id\":1,\"link_id\":9}")
                .andExpect(jsonPath("$.result.isError").value(false));
        verify(records).deleteLink(1L, 9L);
    }

    @Test void imageToolsReturnNativePreviewAndDispatchOnlyAuthorizedUploads() throws Exception {
        when(images.thumbnail(10L)).thenReturn(new MtPhotosThumbnail(new byte[]{1, 2, 3}, "image/png"));
        call("get_mtphotos_thumbnail", "{\"id\":10}")
                .andExpect(jsonPath("$.result.content[0].type").value("image"))
                .andExpect(jsonPath("$.result.content[0].mimeType").value("image/png"))
                .andExpect(jsonPath("$.result.content[0].data").value("AQID"));
        call("upload_image", "{\"content_base64\":\"AQID\"}")
                .andExpect(jsonPath("$.result.isError").value(true));
        verify(images, never()).uploadBase64(any());
        settings.setAllowWrite(true);
        when(images.uploadBase64("AQID")).thenReturn(new OpenImageService.StoredImage("uploads/cover.png", "/oss/bucket/uploads/cover.png"));
        call("upload_image", "{\"content_base64\":\"AQID\"}")
                .andExpect(jsonPath("$.result.isError").value(false));
        verify(images).uploadBase64("AQID");
    }

    @Test void newToolsValidateDatesAndRecordIdsAndPassPatchVerbatim() throws Exception {
        settings.setAllowWrite(true);
        call("get_spending", "{\"date_from\":\"2026-02-30\"}").andExpect(jsonPath("$.result.isError").value(true));
        call("update_purchase", "{\"id\":42,\"purchase_id\":0,\"patch\":{\"notes\":null}}")
                .andExpect(jsonPath("$.result.isError").value(true));
        verifyNoInteractions(spending, records);
        call("update_purchase", "{\"id\":42,\"purchase_id\":7,\"patch\":{\"notes\":null}}")
                .andExpect(jsonPath("$.result.isError").value(false));
        verify(records).patchPurchase(eq(42L), eq(7L), argThat(patch -> patch.size() == 1 && patch.get("notes").isNull()));
    }

    @Test void validatesArgumentsBeforeAnyServiceCall() throws Exception {
        settings.setAllowWrite(true);
        for (String args : List.of("{\"page_size\":101}", "{\"page\":0}", "{\"page\":\"1\"}", "{\"page\":2147483648}",
                "{\"tag_ids\":[\"1\"]}", "{\"unexpected\":1}")) {
            call("list_assets", args).andExpect(jsonPath("$.result.isError").value(true));
        }
        call("create_asset", "{\"name\":\"camera\"}").andExpect(jsonPath("$.result.isError").value(true));
        call("create_asset", "{\"name\":\" \",\"categoryId\":1,\"status\":\"使用中\"}").andExpect(jsonPath("$.result.isError").value(true));
        call("update_asset", "{\"id\":1,\"patch\":{}}").andExpect(jsonPath("$.result.isError").value(true));
        call("update_asset", "{\"id\":1,\"patch\":{\"purchases\":[]}}").andExpect(jsonPath("$.result.isError").value(true));
        call("delete_asset", "{\"id\":9223372036854775808}").andExpect(jsonPath("$.result.isError").value(true));
        verifyNoInteractions(assets, dictionaries, edits);
    }

    @Test void businessErrorsRemainToolErrorsAndUnexpectedErrorsDoNotLeakSecrets() throws Exception {
        when(assets.getAssetDetail(1L)).thenThrow(new BizException(ErrorCode.ASSET_NOT_FOUND));
        call("get_asset", "{\"id\":1}").andExpect(jsonPath("$.result.isError").value(true));
        when(assets.getAssetDetail(2L)).thenThrow(new RuntimeException("SECRET database password"));
        String output = call("get_asset", "{\"id\":2}").andExpect(jsonPath("$.result.isError").value(true))
                .andReturn().getResponse().getContentAsString();
        assertFalse(output.contains("SECRET"));
    }

    @Test void malformedMessagesNotificationsAndUnsupportedMethodsAreHandled() throws Exception {
        rpc("{").andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value(-32700));
        for (String body : List.of("[]", "null", "{}", "{\"jsonrpc\":\"2.0\",\"id\":null,\"method\":\"ping\"}")) {
            rpc(body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value(-32600));
        }
        rpc("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}").andExpect(status().isAccepted()).andExpect(content().string(""));
        rpc("{\"jsonrpc\":\"2.0\",\"method\":\"tools/call\",\"params\":{\"name\":\"delete_asset\",\"arguments\":{\"id\":1}}}")
                .andExpect(status().isBadRequest());
        rpc("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"unknown\"}").andExpect(jsonPath("$.error.code").value(-32601));
        call("unknown", "{}").andExpect(jsonPath("$.error.code").value(-32602));
        mvc.perform(get(McpController.PATH).header("Authorization", "Bearer test-token")).andExpect(status().isMethodNotAllowed());
        mvc.perform(delete(McpController.PATH).header("Authorization", "Bearer test-token")).andExpect(status().isMethodNotAllowed());
        mvc.perform(post(McpController.PATH).header("Authorization", "Bearer test-token").header("MCP-Protocol-Version", "invalid")
                        .contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value(-32600));
        verifyNoInteractions(assets, dictionaries, edits);
    }

    @Test void untrustedOriginsAreRejectedAndConfiguredOriginsCanPreflight() throws Exception {
        mvc.perform(post(McpController.PATH).header("Origin", "https://untrusted.example").header("Authorization", "Bearer test-token")
                .contentType("application/json").content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(options(McpController.PATH).header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST").header("Access-Control-Request-Headers", "authorization,mcp-protocol-version,content-type"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        verifyNoInteractions(assets, dictionaries, edits);
    }

    @Test void rotatingTokenImmediatelyRevokesOldMcpAccess() throws Exception {
        settings.setTokenHash(OpenApiAccessService.hash("new-token"));
        rpc("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}").andExpect(status().isUnauthorized());
    }
}

package com.digiledger.backend.openapi;

import com.digiledger.backend.model.dto.asset.AssetPageDTO;
import com.digiledger.backend.config.UploadProperties;
import com.digiledger.backend.integration.mtphotos.MtPhotosSearchItem;
import com.digiledger.backend.integration.mtphotos.MtPhotosSearchRequest;
import com.digiledger.backend.integration.mtphotos.MtPhotosSearchResponse;
import com.digiledger.backend.integration.mtphotos.MtPhotosService;
import com.digiledger.backend.integration.mtphotos.MtPhotosThumbnail;
import com.digiledger.backend.service.AssetService;
import com.digiledger.backend.service.impl.CoverSuggestionService;
import com.digiledger.backend.service.DashboardService;
import com.digiledger.backend.service.DictService;
import com.digiledger.backend.service.EquipUpgradeService;
import com.digiledger.backend.service.FileService;
import com.digiledger.backend.service.WishlistService;
import com.digiledger.backend.service.impl.DashboardSpendingService;
import com.digiledger.backend.service.impl.MembershipCategoryService;
import com.digiledger.backend.service.impl.MembershipService;
import com.digiledger.backend.util.StoragePathHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import java.util.List;
import java.util.Base64;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(value = {OpenApiController.class, AgentResourcesController.class, OpenApiSettingsController.class,
        OpenImageController.class, OpenLedgerController.class, OpenIntakeController.class, OpenMembershipController.class}, properties = "app.auth.password=test-password-12345")
@Import({OpenImageService.class, UploadProperties.class, AgentInput.class})
class OpenApiControllerTest {
    @MockBean IntakeReviewService reviews;
    @MockBean CoverSuggestionService suggestions;
    @MockBean CoverPreviewService covers;
    @Autowired private MockMvc mvc;
    @MockBean private AssetService assets;
    @MockBean private DictService dictionaries;
    @MockBean private OpenAssetService edits;
    @MockBean private OpenApiAccessService access;
    @MockBean private FileService files;
    @MockBean private MtPhotosService photos;
    @MockBean private StoragePathHelper storage;
    @MockBean private OpenRecordService records;
    @MockBean private DashboardService dashboard;
    @MockBean private DashboardSpendingService spending;
    @MockBean private WishlistService wishlist;
    @MockBean private EquipUpgradeService routes;
    @MockBean private MembershipService memberships;
    @MockBean private MembershipCategoryService membershipCategories;
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aId0AAAAASUVORK5CYII=");
    @BeforeEach void configured() {
        when(access.authorize(null, false)).thenReturn(401);
        when(access.authorize("Bearer valid", false)).thenReturn(0);
        when(access.authorize("Bearer valid", true)).thenReturn(403);
    }
    @Test void intakeReadsAreAvailableWithReadOnlyToken() throws Exception {
        when(reviews.inspect(null, 10L, 50)).thenReturn(new IntakeReviewService.Page(List.of(), 60L));
        mvc.perform(get("/api/open/v1/assets/inspect?after_id=10").header("Authorization", "Bearer valid"))
                .andExpect(jsonPath("$.data.nextAfterId").value(60));
        mvc.perform(get("/api/open/v1/images/cover-search?query=camera").header("Authorization", "Bearer valid"))
                .andExpect(jsonPath("$.code").value(200));
        verify(suggestions).searchByKeyword("camera");
        when(covers.preview(7L, null, null)).thenReturn(new CoverPreviewService.Preview(PNG, "hash"));
        mvc.perform(get("/api/open/v1/images/cover-preview?file_id=7").header("Authorization", "Bearer valid"))
                .andExpect(header().string("X-Cover-SHA256", "hash")).andExpect(content().bytes(PNG));
    }

    @Test void missingTokenIsRejectedBeforeServiceCall() throws Exception {
        mvc.perform(get("/api/open/v1/assets")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(401));
        verifyNoInteractions(assets);
    }
    @Test void readOnlyCannotCreatePatchOrDelete() throws Exception {
        mvc.perform(post("/api/open/v1/assets").header("Authorization", "Bearer valid").contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/open/v1/assets/42").header("Authorization", "Bearer valid").contentType("application/json").content("{\"notes\":\"new\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/open/v1/assets/42").header("Authorization", "Bearer valid")).andExpect(status().isForbidden());
        verifyNoInteractions(assets, edits);
    }
    @Test void membershipEndpointsShareOpenApiAccessAndValidateWriteBodies() throws Exception {
        var url = "/api/open/v1/memberships";
        mvc.perform(get(url).header("Authorization", "Bearer valid").param("keyword", "office"))
                .andExpect(jsonPath("$.code").value(200));
        verify(memberships).list("office", null, null, null, null, null,
                null, null, null, false, false, null, null, 1, 20);
        var body = """
                {"name":"office","billingType":"PERMANENT"}
                """;
        mvc.perform(post(url).header("Authorization", "Bearer valid").contentType("application/json").content(body))
                .andExpect(status().isForbidden());
        when(access.authorize("Bearer valid", true)).thenReturn(0);
        when(memberships.create(any())).thenReturn(4L);
        mvc.perform(post(url).header("Authorization", "Bearer valid").contentType("application/json").content(body))
                .andExpect(jsonPath("$.data").value(4));
        mvc.perform(put(url + "/4").header("Authorization", "Bearer valid").contentType("application/json")
                        .content("""
                                {"licenseKey":"placeholder"}
                                """))
                .andExpect(jsonPath("$.code").value(400));
        verify(memberships, never()).update(anyLong(), any());
    }
    @Test void listBindsFiltersAndPaginates() throws Exception {
        when(assets.pageAssets("使用中", "相机", 3L, null, null, List.of(1L, 2L), 2, 10, "purchaseDate", "desc"))
                .thenReturn(new AssetPageDTO(List.of(), 15, 2, 10));
        mvc.perform(get("/api/open/v1/assets").header("Authorization", "Bearer valid").param("keyword", "相机")
                .param("status", "使用中").param("category_id", "3").param("tag_ids", "1,2").param("page", "2").param("page_size", "10"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(15)).andExpect(jsonPath("$.data.page").value(2));
    }
    @Test void validatesPageSizeAndCreateBody() throws Exception {
        mvc.perform(get("/api/open/v1/assets").header("Authorization", "Bearer valid").param("page_size", "101"))
                .andExpect(jsonPath("$.code").value(400));
        when(access.authorize("Bearer valid", true)).thenReturn(0);
        mvc.perform(post("/api/open/v1/assets").header("Authorization", "Bearer valid").contentType("application/json").content("{\"name\":\"相机\"}"))
                .andExpect(jsonPath("$.code").value(400));
        verifyNoInteractions(assets);
    }
    @Test void validCreationAndPartialEditReachServices() throws Exception {
        when(access.authorize("Bearer valid", true)).thenReturn(0);
        when(assets.createAsset(any())).thenReturn(42L);
        mvc.perform(post("/api/open/v1/assets").header("Authorization", "Bearer valid").contentType("application/json")
                .content("{\"name\":\"相机\",\"categoryId\":3,\"status\":\"使用中\"}"))
                .andExpect(jsonPath("$.data").value(42));
        mvc.perform(patch("/api/open/v1/assets/42").header("Authorization", "Bearer valid").contentType("application/json").content("{\"notes\":\"放在书房\"}"))
                .andExpect(jsonPath("$.code").value(200));
        verify(edits).patch(eq(42L), argThat(node -> "放在书房".equals(node.path("notes").asText())));
    }
    @Test void invalidJsonAndParameterTypesAreClientErrors() throws Exception {
        when(access.authorize("Bearer valid", true)).thenReturn(0);
        mvc.perform(patch("/api/open/v1/assets/42").header("Authorization", "Bearer valid").contentType("application/json").content("[]"))
                .andExpect(jsonPath("$.code").value(400));
        mvc.perform(get("/api/open/v1/assets").header("Authorization", "Bearer valid").param("page", "abc"))
                .andExpect(jsonPath("$.code").value(400));
        verifyNoInteractions(assets, edits);
    }
    @Test void tokenIsOnlyReturnedOnRotationAndNotInSettings() throws Exception {
        var session = new org.springframework.mock.web.MockHttpSession();
        session.setAttribute(com.digiledger.backend.auth.LoginService.AUTHENTICATED, true);
        session.setAttribute(com.digiledger.backend.auth.LoginService.CSRF, "test-csrf");
        OpenApiAccess config = new OpenApiAccess(); config.setTokenHash("SECRET_HASH"); config.setTokenPrefix("dl_prefix");
        when(access.get()).thenReturn(config); when(access.rotate()).thenReturn("dl_only-once");
        mvc.perform(get("/api/settings/open-api").session(session)).andExpect(jsonPath("$.data.tokenHash").doesNotExist())
                .andExpect(jsonPath("$.data.token").doesNotExist()).andExpect(jsonPath("$.data.tokenConfigured").value(true));
        mvc.perform(post("/api/settings/open-api/token").session(session).header("X-CSRF-Token", "test-csrf")).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.data.token").value("dl_only-once"));
    }
    @Test void publicResourcesAreAccessibleWithoutToken() throws Exception {
        mvc.perform(get("/api/agent-resources/api.md")).andExpect(status().isOk()).andExpect(content().contentType("text/plain;charset=UTF-8"));
        mvc.perform(get("/api/agent-resources/mcp.md")).andExpect(status().isOk()).andExpect(content().contentType("text/plain;charset=UTF-8"));
        mvc.perform(get("/api/agent-resources/intake.md")).andExpect(status().isOk()).andExpect(content().contentType("text/plain;charset=UTF-8"));
        mvc.perform(get("/api/agent-resources/openapi.json")).andExpect(status().isOk()).andExpect(jsonPath("$.servers[0].url").value("/api/open/v1"));
        mvc.perform(get("/api/agent-resources/digiledger-skill.zip")).andExpect(status().isOk())
                .andExpect(content().contentType("application/zip"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=digiledger-skill.zip"))
                .andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test void readOnlyCanSearchAndPreviewPrivatePhotosWithBearerToken() throws Exception {
        when(photos.testSearch(new MtPhotosSearchRequest("相机", "CLIP", 2))).thenReturn(
                new MtPhotosSearchResponse("CLIP", 15, 2, 10, 2,
                        List.of(new MtPhotosSearchItem(7L, "camera.png", null, "image", "/internal/thumbnail"))));
        when(photos.getThumbnail(7L)).thenReturn(new MtPhotosThumbnail(PNG, "application/octet-stream"));
        mvc.perform(get("/api/open/v1/images/mtphotos/search").header("Authorization", "Bearer valid")
                        .param("query", "相机").param("mode", "CLIP").param("page", "2"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.data.items[0].thumbnailUrl").value("/images/mtphotos/thumbnail/7"));
        mvc.perform(get("/api/open/v1/images/mtphotos/thumbnail/7").header("Authorization", "Bearer valid"))
                .andExpect(content().contentType("image/png")).andExpect(content().bytes(PNG));
        mvc.perform(get("/api/open/v1/images/mtphotos/thumbnail/7")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/open/v1/images/mtphotos/import/7").header("Authorization", "Bearer valid"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(files);
    }

    @Test void uploadStoresRasterImagesOnlyAfterWriteAuthorization() throws Exception {
        var validFile = new MockMultipartFile("file", "相机.png", "application/octet-stream", PNG);
        mvc.perform(multipart("/api/open/v1/images/upload").file(validFile).header("Authorization", "Bearer valid"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(files);
        when(access.authorize("Bearer valid", true)).thenReturn(0);
        var invalidFile = new MockMultipartFile("file", "fake.png", "image/png", "<svg/>".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/open/v1/images/upload").file(invalidFile).header("Authorization", "Bearer valid"))
                .andExpect(jsonPath("$.code").value(415));
        verifyNoInteractions(files);
        when(files.upload(any())).thenReturn("uploads/camera.png");
        when(storage.toBrowserUrl("uploads/camera.png")).thenReturn("/oss/bucket/uploads/camera.png");
        mvc.perform(multipart("/api/open/v1/images/upload").file(validFile).header("Authorization", "Bearer valid"))
                .andExpect(jsonPath("$.data.objectKey").value("uploads/camera.png"));
        when(photos.getThumbnail(7L)).thenReturn(new MtPhotosThumbnail(PNG, "image/png"));
        mvc.perform(post("/api/open/v1/images/mtphotos/import/7").header("Authorization", "Bearer valid"))
                .andExpect(jsonPath("$.data.objectKey").value("uploads/camera.png"));
        verify(files, times(2)).upload(argThat(file -> "image/png".equals(file.getContentType()) && file.getSize() == PNG.length));
    }

    @Test void expandedLedgerRoutesKeepReadAndWriteAuthorizationSeparate() throws Exception {
        mvc.perform(get("/api/open/v1/wishlist").header("Authorization", "Bearer valid").param("status", "未购买"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        verify(wishlist).listAll("未购买");
        var patchRequest = patch("/api/open/v1/assets/42/purchases/7").header("Authorization", "Bearer valid")
                .contentType("application/json").content("{\"notes\":null}");
        mvc.perform(patchRequest).andExpect(status().isForbidden());
        verifyNoInteractions(records);
        when(access.authorize("Bearer valid", true)).thenReturn(0);
        mvc.perform(patchRequest).andExpect(jsonPath("$.code").value(200));
        verify(records).patchPurchase(eq(42L), eq(7L), argThat(patch -> patch.size() == 1 && patch.get("notes").isNull()));
    }
}

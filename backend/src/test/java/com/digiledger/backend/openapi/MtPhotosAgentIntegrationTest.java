package com.digiledger.backend.openapi;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.config.UploadProperties;
import com.digiledger.backend.integration.externalapi.model.ExternalApiConfig;
import com.digiledger.backend.integration.externalapi.service.ExternalApiConfigServiceImpl;
import com.digiledger.backend.integration.mtphotos.MtPhotosServiceImpl;
import com.digiledger.backend.service.FileService;
import com.digiledger.backend.util.StoragePathHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MtPhotosAgentIntegrationTest {
    @Test void searchesConfiguredGalleryAndImportsThumbnailWithoutReturningUpstreamCredentials() throws Exception {
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aId0AAAAASUVORK5CYII=");
        var upstream = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var redirected = new AtomicInteger();
        upstream.createContext("/gateway/searchCLIP", exchange -> {
            var query = new ObjectMapper().readTree(exchange.getRequestBody());
            if (!"sample-api-key".equals(exchange.getRequestHeaders().getFirst("x-api-key"))
                    || !"相机".equals(query.path("key").asText())) {
                respond(exchange, 403, "text/plain", new byte[0]);
                return;
            }
            respond(exchange, 200, "{\"list\":[{\"id\":7,\"fileName\":\"camera.png\"}]}");
        });
        upstream.createContext("/gateway/fileInfoById/", exchange -> {
            if (exchange.getRequestURI().getPath().endsWith("/9")) {
                exchange.getResponseHeaders().set("Location", "/redirect");
                respond(exchange, 302, "text/plain", new byte[0]);
                return;
            }
            respond(exchange, 200, "{\"md5\":\"abcd\",\"fileName\":\"camera.png\"}");
        });
        upstream.createContext("/auth/auth_code", exchange -> respond(exchange, 200, "{\"auth_code\":\"sample-auth-code\"}"));
        upstream.createContext("/gateway/h220/abcd", exchange -> {
            if (!"id=7&auth_code=sample-auth-code".equals(exchange.getRequestURI().getQuery())) {
                respond(exchange, 401, "text/plain", new byte[0]);
                return;
            }
            respond(exchange, 200, "image/png", png);
        });
        upstream.createContext("/redirect", exchange -> {
            redirected.incrementAndGet();
            respond(exchange, 200, "{\"md5\":\"abcd\"}");
        });
        upstream.start();
        try {
            var config = new ExternalApiConfig();
            config.setBaseUrl("http://127.0.0.1:" + upstream.getAddress().getPort());
            config.setCredentialSecret("sample-api-key");
            config.setTimeoutMs(3000);
            var configs = mock(ExternalApiConfigServiceImpl.class);
            when(configs.requireConfiguredEnabled("MT_PHOTOS")).thenReturn(config);
            var files = mock(FileService.class);
            when(files.upload(any())).thenReturn("uploads/cover.png");
            var images = new OpenImageService(new MtPhotosServiceImpl(configs, new ObjectMapper()), files,
                    mock(StoragePathHelper.class), new UploadProperties());
            var result = images.search("相机", "CLIP", 1);
            assertEquals("/images/mtphotos/thumbnail/7", result.items().get(0).thumbnailUrl());
            assertArrayEquals(png, images.thumbnail(7).content());
            assertEquals("uploads/cover.png", images.importPhoto(7).objectKey());
            verify(files).upload(argThat(file -> "image/png".equals(file.getContentType()) && file.getSize() == png.length));
            assertThrows(BizException.class, () -> images.thumbnail(9));
            assertEquals(0, redirected.get());
        } finally {
            upstream.stop(0);
        }
    }

    private static void respond(HttpExchange exchange, int status, String json) throws IOException {
        respond(exchange, status, "application/json", json.getBytes(StandardCharsets.UTF_8));
    }

    private static void respond(HttpExchange exchange, int status, String type, byte[] bytes) throws IOException {
        try (exchange) {
            exchange.getResponseHeaders().set("Content-Type", type);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }
}

package com.digiledger.backend.controller;

import com.digiledger.backend.common.ApiResponse;
import com.digiledger.backend.common.BizException;
import com.digiledger.backend.config.StorageProperties;
import com.digiledger.backend.integration.cover.ExternalImageImportService;
import com.digiledger.backend.integration.removebg.BackgroundRemovalService;
import com.digiledger.backend.mapper.FileAttachmentMapper;
import com.digiledger.backend.service.AttachmentService;
import com.digiledger.backend.service.FileService;
import com.digiledger.backend.service.impl.AssetCoverService;
import com.digiledger.backend.util.StoragePathHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 字典自定义图标上传接口安全校验单元测试。
 */
class FileControllerIconUploadTest {

    private FileService fileService;
    private FileController fileController;

    @BeforeEach
    void setUp() {
        fileService = mock(FileService.class);
        StorageProperties storageProperties = new StorageProperties();
        storageProperties.setBucket("digiledger");
        StoragePathHelper storagePathHelper = new StoragePathHelper(storageProperties);
        fileController = new FileController(
                fileService,
                storagePathHelper,
                mock(AssetCoverService.class),
                mock(FileAttachmentMapper.class),
                mock(AttachmentService.class),
                mock(BackgroundRemovalService.class),
                mock(ExternalImageImportService.class)
        );
    }

    @Test
    void acceptsValidPngAndUsesServerGeneratedKeyAndExtension() throws Exception {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);

        when(fileService.uploadBytes(any(byte[].class), anyString(), anyString()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        // 即使客户端故意传 .svg 文件名，服务端仍以真实位图为准生成 .png 后缀与安全路径
        MockMultipartFile file = new MockMultipartFile("file", "evil.svg", "image/svg+xml", out.toByteArray());
        ApiResponse<Map<String, String>> response = fileController.uploadDictIcon(file);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> mimeCaptor = ArgumentCaptor.forClass(String.class);
        verify(fileService).uploadBytes(any(byte[].class), keyCaptor.capture(), mimeCaptor.capture());

        String objectKey = keyCaptor.getValue();
        assertTrue(objectKey.startsWith("dict-icons/"));
        assertTrue(objectKey.endsWith(".png"));
        assertEquals("image/png", mimeCaptor.getValue());
        assertEquals(objectKey, response.data().get("objectKey"));
        assertEquals("/oss/digiledger/" + objectKey, response.data().get("url"));
    }

    @Test
    void rejectsSvgAndHtmlDisguisedAsPng() {
        byte[] fakeSvg = "<svg xmlns='http://www.w3.org/2000/svg'><script>alert(1)</script></svg>"
                .getBytes(StandardCharsets.UTF_8);
        MockMultipartFile disguisedSvg = new MockMultipartFile("file", "icon.png", "image/png", fakeSvg);
        assertThrows(BizException.class, () -> fileController.uploadDictIcon(disguisedSvg));

        byte[] fakeHtml = "<html><body><script>alert(1)</script></body></html>"
                .getBytes(StandardCharsets.UTF_8);
        MockMultipartFile disguisedHtml = new MockMultipartFile("file", "icon.jpg", "image/jpeg", fakeHtml);
        assertThrows(BizException.class, () -> fileController.uploadDictIcon(disguisedHtml));
    }
}

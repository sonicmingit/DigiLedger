package com.digiledger.backend.controller;

import com.digiledger.backend.common.ApiResponse;
import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.mapper.FileAttachmentMapper;
import com.digiledger.backend.integration.cover.ExternalImageImportService;
import com.digiledger.backend.model.dto.asset.CoverApplyResponse;
import com.digiledger.backend.model.dto.asset.RemoveBgRequest;
import com.digiledger.backend.model.dto.asset.RemoveBgResponse;
import com.digiledger.backend.model.dto.attachment.AttachmentResponse;
import com.digiledger.backend.integration.removebg.BackgroundRemovalService;
import com.digiledger.backend.service.AttachmentService;
import com.digiledger.backend.service.FileService;
import com.digiledger.backend.service.impl.AssetCoverService;
import com.digiledger.backend.util.DictIconHelper;
import com.digiledger.backend.util.InMemoryMultipartFile;
import com.digiledger.backend.util.StoragePathHelper;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

/**
 * 文件上传相关接口
 */
@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileService fileService;
    private final StoragePathHelper storagePathHelper;
    private final AssetCoverService assetCoverService;
    private final FileAttachmentMapper fileAttachmentMapper;
    private final AttachmentService attachmentService;
    private final BackgroundRemovalService backgroundRemovalService;
    private final ExternalImageImportService externalImageImportService;


    public FileController(FileService fileService,
                          StoragePathHelper storagePathHelper,
                          AssetCoverService assetCoverService,
                          FileAttachmentMapper fileAttachmentMapper,
                          AttachmentService attachmentService,
                          BackgroundRemovalService backgroundRemovalService,
                          ExternalImageImportService externalImageImportService) {
        this.fileService = fileService;
        this.storagePathHelper = storagePathHelper;
        this.assetCoverService = assetCoverService;
        this.fileAttachmentMapper = fileAttachmentMapper;
        this.attachmentService = attachmentService;
        this.backgroundRemovalService = backgroundRemovalService;
        this.externalImageImportService = externalImageImportService;
    }

    /** 自定义字典图标最大字节数（2 MB）。 */
    private static final long MAX_DICT_ICON_BYTES = 2L * 1024 * 1024;

    @PostMapping("/upload")
    public ApiResponse<Map<String, String>> upload(@RequestParam(name = "file") MultipartFile file) {
        String objectKey = fileService.upload(file);
        String publicUrl = storagePathHelper.toBrowserUrl(objectKey);
        return ApiResponse.success(Map.of(
                "objectKey", objectKey,
                "url", publicUrl != null ? publicUrl : ""
        ));
    }

    /**
     * 品牌与平台自定义图标专用上传接口。
     *
     * <p>服务端按文件头魔数与位图解码校验仅允许 PNG、JPEG、WebP，且由服务端生成安全扩展名与对象键，
     * 不信任客户端声明的 MIME 类型与原始文件名。</p>
     */
    @PostMapping("/upload-icon")
    public ApiResponse<Map<String, String>> uploadDictIcon(@RequestParam(name = "file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "图标文件不能为空");
        }
        if (file.getSize() > MAX_DICT_ICON_BYTES) {
            throw new BizException(ErrorCode.FILE_TOO_LARGE, "图标文件不能超过 2MB");
        }
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException ex) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "读取图标文件失败");
        }
        if (content.length == 0 || content.length > MAX_DICT_ICON_BYTES) {
            throw new BizException(ErrorCode.FILE_TOO_LARGE, "图标文件大小不合法");
        }
        VerifiedBitmap bitmap = verifyBitmapIcon(content);
        String objectName = DictIconHelper.DICT_ICON_OBJECT_PREFIX
                + LocalDate.now() + "/" + UUID.randomUUID() + bitmap.extension();
        String objectKey = fileService.uploadBytes(content, objectName, bitmap.contentType());
        String publicUrl = storagePathHelper.toBrowserUrl(objectKey);
        return ApiResponse.success(Map.of(
                "objectKey", objectKey,
                "url", publicUrl != null ? publicUrl : ""
        ));
    }

    /** 将外接搜图的远程图片保存到本地存储，供新增物品和抠图预览复用。 */
    @PostMapping("/import-remote-image")
    public ApiResponse<Map<String, String>> importRemoteImage(@RequestBody Map<String, String> request) {
        String sourceUrl = request == null ? null : request.get("sourceUrl");
        if (sourceUrl == null || sourceUrl.isBlank()) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "图片地址不能为空");
        }
        String objectKey = fileService.upload(externalImageImportService.download(sourceUrl));
        String publicUrl = storagePathHelper.toBrowserUrl(objectKey);
        return ApiResponse.success(Map.of(
                "objectKey", objectKey,
                "url", publicUrl != null ? publicUrl : ""
        ));
    }

    @PostMapping("/remove-bg")
    public ApiResponse<RemoveBgResponse> removeBackground(@RequestBody @Valid RemoveBgRequest request) {
        if (request.getAssetId() == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "资产编号不能为空");
        }
        String objectKey = resolveObjectKey(request);
        CoverApplyResponse response = assetCoverService.removeBackground(request.getAssetId(), objectKey);
        return ApiResponse.success(new RemoveBgResponse(response.attachmentId(), response.url()));
    }

    /**
     * 新增或编辑页使用的临时抠图预览。图片不落库，只有用户确认后前端才上传为新封面。
     */
    @PostMapping("/remove-bg-preview-binary")
    public ResponseEntity<byte[]> previewRemoveBackgroundBinary(@RequestBody @Valid RemoveBgRequest request) {
        String objectKey = resolveObjectKey(request);
        byte[] origin = fileService.download(objectKey);
        byte[] result = backgroundRemovalService.removeBackground(request.getAssetId(), origin, "no-bg-preview.png");
        return ResponseEntity.ok().contentType(resolveImageMediaType(result)).body(result);
    }

    @PostMapping("/remove-bg-preview")
    public ApiResponse<RemoveBgResponse> previewRemoveBackground(@RequestBody @Valid RemoveBgRequest request) {
        String objectKey = resolveObjectKey(request);
        byte[] origin = fileService.download(objectKey);
        byte[] result = backgroundRemovalService.removeBackground(request.getAssetId(), origin, "no-bg-preview.png");
        String extra = buildExtra("remove-bg-preview", objectKey);
        AttachmentResponse attachment = attachmentService.upload(
                new InMemoryMultipartFile("file", "no-bg-preview.png", "image/png", result),
                "ASSET_COVER",
                request.getAssetId(),
                extra
        );
        String url = storagePathHelper.toBrowserUrl(attachment.objectKey());
        return ApiResponse.success(new RemoveBgResponse(attachment.id(), url));
    }

    private String resolveObjectKey(RemoveBgRequest request) {
        if (request.getAttachmentId() != null) {
            var attachment = fileAttachmentMapper.findById(request.getAttachmentId());
            if (attachment == null) {
                throw new BizException(ErrorCode.ATTACHMENT_NOT_FOUND, "附件不存在");
            }
            return attachment.getObjectKey();
        }
        String coverUrl = request.getCoverUrl();
        if (coverUrl != null && !coverUrl.isBlank()) {
            String objectKey = storagePathHelper.toObjectKey(coverUrl);
            if (objectKey == null || objectKey.isBlank()) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "当前封面不是本地上传图片，请先上传图片后再抠图");
            }
            return objectKey;
        }
        throw new BizException(ErrorCode.VALIDATION_ERROR, "请提供封面附件或封面地址");
    }

    private String buildExtra(String type, String objectKey) {
        return assetCoverService.toExtra(Map.of("type", type, "objectKey", objectKey));
    }

    private MediaType resolveImageMediaType(byte[] content) {
        if (content == null || content.length < 12) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "抠图服务未返回有效图片");
        }
        if ((content[0] & 0xFF) == 0x89 && content[1] == 'P' && content[2] == 'N' && content[3] == 'G') {
            return MediaType.IMAGE_PNG;
        }
        if ((content[0] & 0xFF) == 0xFF && (content[1] & 0xFF) == 0xD8 && (content[2] & 0xFF) == 0xFF) {
            return MediaType.IMAGE_JPEG;
        }
        if (content[0] == 'R' && content[1] == 'I' && content[2] == 'F' && content[3] == 'F'
                && content[8] == 'W' && content[9] == 'E' && content[10] == 'B' && content[11] == 'P') {
            return MediaType.parseMediaType("image/webp");
        }
        throw new BizException(ErrorCode.INTERNAL_ERROR, "抠图服务未返回有效图片");
    }

    private VerifiedBitmap verifyBitmapIcon(byte[] content) {
        if (content.length >= 8
                && (content[0] & 0xFF) == 0x89 && content[1] == 'P' && content[2] == 'N'
                && content[3] == 'G' && (content[4] & 0xFF) == 0x0D && (content[5] & 0xFF) == 0x0A
                && (content[6] & 0xFF) == 0x1A && (content[7] & 0xFF) == 0x0A) {
            ensureDecodableBitmap(content);
            return new VerifiedBitmap(".png", MediaType.IMAGE_PNG_VALUE);
        }
        if (content.length >= 3
                && (content[0] & 0xFF) == 0xFF && (content[1] & 0xFF) == 0xD8
                && (content[2] & 0xFF) == 0xFF) {
            ensureDecodableBitmap(content);
            return new VerifiedBitmap(".jpg", MediaType.IMAGE_JPEG_VALUE);
        }
        if (isValidWebp(content)) {
            return new VerifiedBitmap(".webp", "image/webp");
        }
        throw new BizException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "图标仅支持有效的 PNG、WebP 或 JPG 位图文件");
    }

    private void ensureDecodableBitmap(byte[] content) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(content));
            if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0) {
                throw new BizException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "图标文件内容损坏或不是有效图片");
            }
        } catch (IOException ex) {
            throw new BizException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "图标文件解析失败，请重新选择图片");
        }
    }

    private boolean isValidWebp(byte[] content) {
        if (content.length < 16) {
            return false;
        }
        boolean riffWebp = content[0] == 'R' && content[1] == 'I' && content[2] == 'F' && content[3] == 'F'
                && content[8] == 'W' && content[9] == 'E' && content[10] == 'B' && content[11] == 'P';
        if (!riffWebp) {
            return false;
        }
        // WebP 图像块头必须为 VP8 、VP8L 或 VP8X
        return content[12] == 'V' && content[13] == 'P' && content[14] == '8'
                && (content[15] == ' ' || content[15] == 'L' || content[15] == 'X');
    }

    private record VerifiedBitmap(String extension, String contentType) {
    }

}

package com.digiledger.backend.openapi;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.config.UploadProperties;
import com.digiledger.backend.integration.mtphotos.MtPhotosSearchItem;
import com.digiledger.backend.integration.mtphotos.MtPhotosSearchRequest;
import com.digiledger.backend.integration.mtphotos.MtPhotosSearchResponse;
import com.digiledger.backend.integration.mtphotos.MtPhotosService;
import com.digiledger.backend.integration.mtphotos.MtPhotosThumbnail;
import com.digiledger.backend.model.dto.asset.AssetDetailDTO;
import com.digiledger.backend.service.FileService;
import com.digiledger.backend.util.InMemoryMultipartFile;
import com.digiledger.backend.util.StoragePathHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Base64;

@Service
public class OpenImageService {
    static final String THUMBNAILS = "/images/mtphotos/thumbnail/";
    private static final int MCP_MAX_BYTES = 4 * 1024 * 1024;
    private final MtPhotosService photos;
    private final FileService files;
    private final StoragePathHelper storage;
    private final UploadProperties upload;

    public OpenImageService(MtPhotosService photos, FileService files, StoragePathHelper storage, UploadProperties upload) {
        this.photos = photos;
        this.files = files;
        this.storage = storage;
        this.upload = upload;
    }

    public MtPhotosSearchResponse search(String query, String mode, int page) {
        if (query == null || query.isBlank() || query.length() > 200) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "搜索词需为 1–200 字");
        }
        if (!"KEYWORD".equals(mode) && !"CLIP".equals(mode)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "搜索模式需为 KEYWORD 或 CLIP");
        }
        if (page < 1 || page > 1000000) throw new BizException(ErrorCode.VALIDATION_ERROR, "分页参数无效");
        var result = photos.testSearch(new MtPhotosSearchRequest(query, mode, page));
        var items = result.items().stream().map(item -> new MtPhotosSearchItem(item.id(), item.fileName(),
                item.capturedAt(), item.fileType(), THUMBNAILS + item.id())).toList();
        return new MtPhotosSearchResponse(result.mode(), result.totalCount(), result.page(),
                result.pageSize(), result.totalPages(), items);
    }

    public MtPhotosThumbnail thumbnail(long fileId) {
        var thumbnail = photos.getThumbnail(fileId);
        byte[] bytes = thumbnail.content();
        return new MtPhotosThumbnail(bytes, imageType(bytes));
    }

    public MtPhotosThumbnail assetImage(AssetDetailDTO asset, String kind, Long recordId, int index) {
        if (index < 0 || ("cover".equals(kind) && index != 0)
                || (recordId != null && ("cover".equals(kind) || "gallery".equals(kind)))) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "封面和主图无需交易 ID，主图及附件索引从 0 开始");
        }
        String reference = switch (kind) {
            case "cover" -> asset.coverImageUrl();
            case "gallery" -> asset.imageUrls().stream().skip(index).findFirst().orElse(null);
            case "purchase" -> asset.purchases().stream().filter(p -> p.id().equals(recordId))
                    .flatMap(p -> p.attachments().stream()).skip(index).findFirst().orElse(null);
            case "sale" -> asset.sales().stream().filter(s -> s.id().equals(recordId))
                    .flatMap(s -> s.attachments().stream()).skip(index).findFirst().orElse(null);
            default -> null;
        };
        if (reference == null || !reference.startsWith("/oss/")) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "未找到对应的账本图片，请核对记录 ID、类型和附件索引");
        }
        String key = storage.toObjectKey(reference);
        if (key == null || !reference.equals(storage.toBrowserUrl(key))) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "图片引用无效");
        }
        byte[] bytes = files.download(key);
        checkSize(bytes.length, upload.getMaxSizeMb() * 1024 * 1024);
        return new MtPhotosThumbnail(bytes, imageType(bytes));
    }

    public StoredImage importPhoto(long fileId) {
        return store(thumbnail(fileId).content());
    }

    public StoredImage upload(MultipartFile file) throws IOException {
        checkSize(file.getSize(), upload.getMaxSizeMb() * 1024 * 1024);
        return store(file.getBytes());
    }

    public StoredImage uploadBase64(String content) {
        if (content.length() > ((MCP_MAX_BYTES + 2) / 3) * 4) {
            throw new BizException(ErrorCode.FILE_TOO_LARGE, "MCP 图片超过 4 MiB，请使用 multipart 上传");
        }
        byte[] bytes = Base64.getDecoder().decode(content);
        checkSize(bytes.length, MCP_MAX_BYTES);
        return store(bytes);
    }

    StoredImage store(byte[] content) {
        checkSize(content.length, upload.getMaxSizeMb() * 1024 * 1024);
        String type = imageType(content);
        String extension = type.substring("image/".length());
        String key = files.upload(new InMemoryMultipartFile("file", "image." + extension, type, content));
        return new StoredImage(key, storage.toBrowserUrl(key));
    }

    private static void checkSize(long size, long maximum) {
        if (size == 0) throw new BizException(ErrorCode.VALIDATION_ERROR, "图片不能为空");
        if (size > maximum) throw new BizException(ErrorCode.FILE_TOO_LARGE, "图片超过上传大小限制");
    }

    private static String imageType(byte[] bytes) {
        if (startsWith(bytes, 0, 0x89, 'P', 'N', 'G', 13, 10, 26, 10)) return "image/png";
        if (startsWith(bytes, 0, 0xFF, 0xD8, 0xFF)) return "image/jpeg";
        if (startsWith(bytes, 0, 'R', 'I', 'F', 'F') && startsWith(bytes, 8, 'W', 'E', 'B', 'P')) return "image/webp";
        if (startsWith(bytes, 0, 'G', 'I', 'F', '8', '7', 'a') || startsWith(bytes, 0, 'G', 'I', 'F', '8', '9', 'a')) return "image/gif";
        throw new BizException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "仅支持 PNG、JPEG、WebP 和 GIF 图片");
    }

    private static boolean startsWith(byte[] bytes, int offset, int... signature) {
        if (bytes.length < offset + signature.length) return false;
        for (int index = 0; index < signature.length; index++) {
            if (Byte.toUnsignedInt(bytes[offset + index]) != signature[index]) return false;
        }
        return true;
    }

    public record StoredImage(String objectKey, String url) {}
}

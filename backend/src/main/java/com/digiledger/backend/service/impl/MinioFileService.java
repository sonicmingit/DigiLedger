package com.digiledger.backend.service.impl;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.digiledger.backend.config.StorageProperties;
import com.digiledger.backend.config.UploadProperties;
import com.digiledger.backend.service.FileService;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.GetObjectResponse;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.UUID;

/**
 * 基于 MinIO 的上传实现。
 */
@Service
public class MinioFileService implements FileService {

    private final MinioClient minioClient;
    private final StorageProperties storageProperties;
    private final UploadProperties uploadProperties;

    public MinioFileService(MinioClient minioClient,
                             StorageProperties storageProperties,
                             UploadProperties uploadProperties) {
        this.minioClient = minioClient;
        this.uploadProperties = uploadProperties;
        this.storageProperties = storageProperties;
    }

    @Override
    public String upload(MultipartFile file) {
        validateFile(file);
        String objectName = buildObjectName(file.getOriginalFilename());
        try (InputStream inputStream = file.getInputStream()) {
            ensureBucket();
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(storageProperties.getBucket())
                    .object(objectName)
                    .contentType(file.getContentType())
                    .stream(inputStream, file.getSize(), -1)
                    .build());
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "上传失败: " + e.getMessage());
        }
        return objectName;
    }

    @Override
    public String uploadBytes(byte[] content, String objectName, String contentType) {
        if (content == null || content.length == 0) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "文件不能为空");
        }
        try (InputStream inputStream = new ByteArrayInputStream(content)) {
            ensureBucket();
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(storageProperties.getBucket())
                    .object(objectName)
                    .contentType(contentType)
                    .stream(inputStream, content.length, -1)
                    .build());
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "上传失败: " + e.getMessage());
        }
        return objectName;
    }

    @Override
    public void delete(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return;
        }
        try {
            minioClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(storageProperties.getBucket())
                    .object(objectKey)
                    .build());
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "删除失败: " + e.getMessage());
        }
    }

    @Override
    public byte[] download(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return new byte[0];
        }
        try (GetObjectResponse response = minioClient.getObject(GetObjectArgs.builder()
                .bucket(storageProperties.getBucket())
                .object(objectKey)
                .build())) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int read;
            while ((read = response.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
            return buffer.toByteArray();
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "读取文件失败: " + e.getMessage());
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "文件不能为空");
        }
        long maxBytes = uploadProperties.getMaxSizeMb() * 1024 * 1024;
        if (file.getSize() > maxBytes) {
            throw new BizException(ErrorCode.FILE_TOO_LARGE, "文件超过" + uploadProperties.getMaxSizeMb() + "MB 限制");
        }
        if (uploadProperties.getAllowedContentTypes() != null
                && !uploadProperties.getAllowedContentTypes().isEmpty()
                && !uploadProperties.getAllowedContentTypes().contains(file.getContentType())) {
            throw new BizException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "不支持该文件类型：" + file.getContentType());
        }
    }

    private void ensureBucket() throws Exception {
        BucketExistsArgs existsArgs = BucketExistsArgs.builder()
                .bucket(storageProperties.getBucket())
                .build();
        if (!minioClient.bucketExists(existsArgs)) {
            MakeBucketArgs.Builder builder = MakeBucketArgs.builder()
                    .bucket(storageProperties.getBucket());
            if (storageProperties.getRegion() != null && !storageProperties.getRegion().isBlank()) {
                builder.region(storageProperties.getRegion());
            }
            minioClient.makeBucket(builder.build());
        }
    }

    private String buildObjectName(String originalFilename) {
        String suffix = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            suffix = originalFilename.substring(originalFilename.lastIndexOf('.'));
        }
        return "uploads/" + LocalDate.now() + "/" + UUID.randomUUID() + suffix;
    }

}

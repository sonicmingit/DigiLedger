package com.digiledger.backend.task;

import com.digiledger.backend.config.StorageProperties;
import com.digiledger.backend.mapper.DictBrandMapper;
import com.digiledger.backend.mapper.DictMembershipQuickLoginMapper;
import com.digiledger.backend.mapper.DictMembershipUsePlatformMapper;
import com.digiledger.backend.mapper.DictPlatformMapper;
import com.digiledger.backend.mapper.DigitalMembershipMapper;
import com.digiledger.backend.mapper.FileAttachmentMapper;
import com.digiledger.backend.model.entity.FileAttachment;
import com.digiledger.backend.model.dto.attachment.UnusedAttachmentResponse;
import com.digiledger.backend.util.DictIconHelper;
import com.digiledger.backend.util.StoragePathHelper;
import io.minio.*;
import io.minio.messages.Item;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 定期清理未使用的附件文件任务
 */
@Component
public class CleanupUnusedAttachmentsTask {

    private static final Logger logger = LoggerFactory.getLogger(CleanupUnusedAttachmentsTask.class);

    /** 新上传但尚未提交保存的字典图标保护窗口（小时），避免编辑期间被误清理。 */
    private static final Duration PENDING_DICT_ICON_GRACE_PERIOD = Duration.ofHours(24);

    private final FileAttachmentMapper fileAttachmentMapper;
    private final DictBrandMapper dictBrandMapper;
    private final DictMembershipQuickLoginMapper dictMembershipQuickLoginMapper;
    private final DictMembershipUsePlatformMapper dictMembershipUsePlatformMapper;
    private final DictPlatformMapper dictPlatformMapper;
    private final DigitalMembershipMapper digitalMembershipMapper;
    private final MinioClient minioClient;
    private final StorageProperties storageProperties;
    private final StoragePathHelper storagePathHelper;
    private final DictIconHelper dictIconHelper;

    public CleanupUnusedAttachmentsTask(FileAttachmentMapper fileAttachmentMapper,
                                       DictBrandMapper dictBrandMapper,
                                       DictMembershipQuickLoginMapper dictMembershipQuickLoginMapper,
                                       DictMembershipUsePlatformMapper dictMembershipUsePlatformMapper,
                                       DictPlatformMapper dictPlatformMapper,
                                       DigitalMembershipMapper digitalMembershipMapper,
                                       MinioClient minioClient,
                                       StorageProperties storageProperties,
                                       StoragePathHelper storagePathHelper,
                                       DictIconHelper dictIconHelper) {
        this.fileAttachmentMapper = fileAttachmentMapper;
        this.dictBrandMapper = dictBrandMapper;
        this.dictMembershipQuickLoginMapper = dictMembershipQuickLoginMapper;
        this.dictMembershipUsePlatformMapper = dictMembershipUsePlatformMapper;
        this.dictPlatformMapper = dictPlatformMapper;
        this.digitalMembershipMapper = digitalMembershipMapper;
        this.minioClient = minioClient;
        this.storageProperties = storageProperties;
        this.storagePathHelper = storagePathHelper;
        this.dictIconHelper = dictIconHelper;
    }

    /**
     * todo 定时删除
     * 每天凌晨2点执行清理任务
     * 可以通过调整cron表达式来改变执行频率
     */
    //@Scheduled(cron = "0 0 2 * * ?")
    public void cleanupUnusedAttachments() {
        String bucketName = storageProperties.getBucket();
        if (!StringUtils.hasText(bucketName)) {
            logger.warn("存储桶名称未配置，跳过清理任务");
            return;
        }

        logger.info("开始执行未使用附件文件清理任务");

        try {
            ensureBucket();
            logger.debug("MinIO连接可用，已验证存储桶：{}", bucketName);
        } catch (Exception connectionException) {
            logger.error("MinIO连接测试失败，请检查配置和网络连接", connectionException);
            return;
        }

        try {
            // 获取所有未被软删除的附件记录
            Set<String> activeObjectKeys = getActiveObjectKeys();
            logger.info("系统中共有 {} 个活跃附件", activeObjectKeys.size());

            // 遍历MinIO中的所有对象
            Iterable<Result<Item>> results = minioClient.listObjects(
                ListObjectsArgs.builder()
                    .bucket(bucketName)
                    .recursive(true)
                    .build()
            );

            int cleanedCount = 0;
            for (Result<Item> result : results) {
                try {
                    Item item = result.get();
                    String objectKey = item.objectName();

                    // 如果该对象不在活跃附件列表中且不在新上传字典图标保护期内，删除前再次实时复核引用
                    if (!activeObjectKeys.contains(objectKey)
                            && !isPendingDictIconWithinGrace(objectKey, item.lastModified())) {
                        if (getActiveObjectKeys().contains(objectKey)) {
                            logger.info("删除前复核发现对象已被引用，跳过清理: {}", objectKey);
                            continue;
                        }
                        try {
                            minioClient.removeObject(
                                RemoveObjectArgs.builder()
                                    .bucket(bucketName)
                                    .object(objectKey)
                                    .build()
                            );
                            logger.info("已删除未使用的文件: {}", objectKey);
                            cleanedCount++;
                        } catch (Exception removeException) {
                            logger.error("删除MinIO对象失败，对象键: {}", objectKey, removeException);
                        }
                    }
                } catch (Exception e) {
                    logger.error("处理MinIO对象时发生错误", e);
                }
            }

            logger.info("清理任务完成，共删除 {} 个未使用的文件", cleanedCount);
        } catch (Exception e) {
            logger.error("执行清理任务时发生错误", e);
        }
    }

    /**
     * 获取将要被清理的未使用文件列表（不实际执行删除）
     * @return 将要被清理的文件列表，包含对象键与完整访问URL
     */
    public List<UnusedAttachmentResponse> getUnusedAttachments() {
        List<UnusedAttachmentResponse> unusedFiles = new ArrayList<>();
        String bucketName = storageProperties.getBucket();

        if (!StringUtils.hasText(bucketName)) {
            logger.warn("存储桶名称未配置，无法获取未使用附件列表");
            return unusedFiles;
        }

        try {
            ensureBucket();
            logger.debug("MinIO连接可用，已验证存储桶：{}", bucketName);
        } catch (Exception connectionException) {
            logger.error("MinIO连接测试失败，请检查配置和网络连接", connectionException);
            return unusedFiles;
        }

        try {
            // 获取所有未被软删除的附件记录
            Set<String> activeObjectKeys = getActiveObjectKeys();
            logger.info("系统中共有 {} 个活跃附件", activeObjectKeys.size());

            // 遍历MinIO中的所有对象
            Iterable<Result<Item>> results = minioClient.listObjects(
                ListObjectsArgs.builder()
                    .bucket(bucketName)
                    .recursive(true)
                    .build()
            );

            for (Result<Item> result : results) {
                try {
                    Item item = result.get();
                    String objectKey = item.objectName();

                    // 如果该对象不在活跃附件列表中且不在新上传字典图标保护期内，则加入待清理列表
                    if (!activeObjectKeys.contains(objectKey)
                            && !isPendingDictIconWithinGrace(objectKey, item.lastModified())) {
                        String fullUrl = storagePathHelper.toBrowserUrl(objectKey);
                        unusedFiles.add(new UnusedAttachmentResponse(
                            objectKey,
                            fullUrl
                        ));
                    }
                } catch (Exception e) {
                    logger.error("处理MinIO对象时发生错误", e);
                }
            }
        } catch (Exception e) {
            logger.error("获取未使用附件列表时发生错误: {}", e.getMessage());
            // 不抛出异常，而是返回空列表
        }
        
        return unusedFiles;
    }

    /**
     * 根据前端选择清理指定的未使用文件
     * @param objectKeys 待清理的对象键列表
     */
    public void cleanupUnusedAttachments(List<String> objectKeys) {
        if (objectKeys == null || objectKeys.isEmpty()) {
            cleanupUnusedAttachments();
            return;
        }

        String bucketName = storageProperties.getBucket();
        if (!StringUtils.hasText(bucketName)) {
            logger.warn("存储桶名称未配置，跳过清理任务");
            return;
        }

        try {
            ensureBucket();
            logger.debug("MinIO连接可用，已验证存储桶：{}", bucketName);
        } catch (Exception connectionException) {
            logger.error("MinIO连接测试失败，请检查配置和网络连接", connectionException);
            return;
        }

        try {
            int cleanedCount = 0;
            for (String objectKey : objectKeys) {
                // 每次删除前实时复核活跃引用与新上传图标保护期，避免旧快照误删并发保存的对象。
                if (getActiveObjectKeys().contains(objectKey) || isPendingDictIconProtected(bucketName, objectKey)) {
                    logger.warn("跳过仍被引用或处于保护期的文件，不予删除：{}", objectKey);
                    continue;
                }
                try {
                    minioClient.removeObject(
                        RemoveObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectKey)
                            .build()
                    );
                    cleanedCount++;
                    logger.info("已按选择删除未使用的文件: {}", objectKey);
                } catch (Exception removeException) {
                    logger.error("删除MinIO对象失败，对象键: {}", objectKey, removeException);
                }
            }
            logger.info("选中清理任务完成，共删除 {} 个未使用的文件", cleanedCount);
        } catch (Exception e) {
            logger.error("执行选中清理任务时发生错误", e);
        }
    }

    /**
     * 获取所有未被软删除的附件记录
     */
    private List<FileAttachment> getAllActiveAttachments() {
        return fileAttachmentMapper.findAllActive();
    }

    private Set<String> getActiveObjectKeys() {
        List<FileAttachment> activeAttachments = getAllActiveAttachments();
        Set<String> activeObjectKeys = new HashSet<>();

        for (FileAttachment attachment : activeAttachments) {
            if (StringUtils.hasText(attachment.getObjectKey())) {
                activeObjectKeys.add(attachment.getObjectKey());
            }
        }
        // 将品牌、平台、数字会员及使用平台中引用的自定义 OSS 图标纳入活跃对象保护，避免被清理任务误删。
        collectDictIconObjectKeys(dictBrandMapper.findAllIcons(), activeObjectKeys);
        collectDictIconObjectKeys(dictPlatformMapper.findAllIcons(), activeObjectKeys);
        collectDictIconObjectKeys(digitalMembershipMapper.findAllActiveIcons(), activeObjectKeys);
        collectDictIconObjectKeys(dictMembershipUsePlatformMapper.findAllActiveIcons(), activeObjectKeys);
        collectDictIconObjectKeys(dictMembershipQuickLoginMapper.findAllActiveIcons(), activeObjectKeys);
        return activeObjectKeys;
    }

    private void collectDictIconObjectKeys(List<String> icons, Set<String> target) {
        if (icons == null || icons.isEmpty()) {
            return;
        }
        for (String icon : icons) {
            String objectKey = dictIconHelper.extractOssObjectKey(icon);
            if (StringUtils.hasText(objectKey)) {
                target.add(objectKey);
            }
        }
    }

    private boolean isPendingDictIconWithinGrace(String objectKey, ZonedDateTime lastModified) {
        if (!StringUtils.hasText(objectKey) || !objectKey.startsWith(DictIconHelper.DICT_ICON_OBJECT_PREFIX)) {
            return false;
        }
        if (lastModified == null) {
            return true;
        }
        return lastModified.isAfter(ZonedDateTime.now().minus(PENDING_DICT_ICON_GRACE_PERIOD));
    }

    private boolean isPendingDictIconProtected(String bucketName, String objectKey) {
        if (!StringUtils.hasText(objectKey) || !objectKey.startsWith(DictIconHelper.DICT_ICON_OBJECT_PREFIX)) {
            return false;
        }
        try {
            StatObjectResponse stat = minioClient.statObject(
                StatObjectArgs.builder()
                    .bucket(bucketName)
                    .object(objectKey)
                    .build()
            );
            return isPendingDictIconWithinGrace(objectKey, stat.lastModified());
        } catch (Exception ex) {
            logger.warn("查询字典图标保护状态失败，保守跳过删除：{}", objectKey, ex);
            return true;
        }
    }

    private void ensureBucket() throws Exception {
        BucketExistsArgs existsArgs = BucketExistsArgs.builder()
            .bucket(storageProperties.getBucket())
            .build();
        if (!minioClient.bucketExists(existsArgs)) {
            MakeBucketArgs.Builder builder = MakeBucketArgs.builder()
                .bucket(storageProperties.getBucket());
            if (StringUtils.hasText(storageProperties.getRegion())) {
                builder.region(storageProperties.getRegion());
            }
            minioClient.makeBucket(builder.build());
        }
    }
}

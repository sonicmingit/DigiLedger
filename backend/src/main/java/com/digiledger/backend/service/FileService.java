package com.digiledger.backend.service;

import org.springframework.web.multipart.MultipartFile;

/**
 * 文件上传服务抽象
 */
public interface FileService {

    /**
     * 上传文件并返回存储路径 key
     */
    String upload(MultipartFile file);

    /**
     * 使用服务端指定的对象键与媒体类型上传字节内容，避免信任客户端文件名与后缀。
     *
     * @param content     文件字节内容
     * @param objectName  服务端生成的安全对象键
     * @param contentType 服务端校验后的媒体类型
     * @return 实际写入的对象键
     */
    String uploadBytes(byte[] content, String objectName, String contentType);

    /**
     * 删除已有的存储文件
     */
    void delete(String objectKey);

    /**
     * 读取已经上传的文件
     */
    byte[] download(String objectKey);
}

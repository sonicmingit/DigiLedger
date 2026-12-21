package com.digiledger.backend.util;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;

import java.net.URI;

/**
 * 安全的 HTTP/HTTPS 外链校验器（拒绝 javascript: / data: / 协议省略 / userinfo）。
 */
public final class SafeUrlValidator {

    private SafeUrlValidator() {}

    public static String normalizeHttpUrlOrNull(String raw, String fieldLabel) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.startsWith("//")) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, fieldLabel + "不支持省略协议");
        }
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, fieldLabel + "仅支持 http:// 或 https://");
            }
            if (uri.getHost() == null || uri.getHost().isBlank()) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, fieldLabel + "格式不合法");
            }
            if (uri.getRawUserInfo() != null) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, fieldLabel + "不允许包含账号密码信息");
            }
            return uri.toASCIIString();
        } catch (BizException ex) {
            throw ex;
        } catch (IllegalArgumentException ex) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, fieldLabel + "格式不合法");
        }
    }
}

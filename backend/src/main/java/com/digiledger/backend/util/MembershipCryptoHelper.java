package com.digiledger.backend.util;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 数字会员激活码 AES-256-GCM 加密工具。
 *
 * <p>密文格式：{@code enc:v1:<keyId>:<base64(iv_12B || ciphertext || tag_16B)>}。
 * 支持多钥轮换读取，严禁明文回退；任何异常均脱敏后抛出，避免密钥或明文泄漏到日志/响应。</p>
 */
@Component
public class MembershipCryptoHelper {

    private static final String PREFIX = "enc:v1:";
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;
    private static final int KEY_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final String activeKeyId;
    private final Map<String, byte[]> keys;

    @Autowired
    public MembershipCryptoHelper(
            @Value("${DL_MEMBERSHIP_ACTIVE_KEY_ID:}") String activeKeyId,
            @Value("${DL_MEMBERSHIP_KEYS_JSON:}") String keysJson,
            ObjectMapper objectMapper) {
        this.activeKeyId = activeKeyId == null ? "" : activeKeyId.trim();
        this.keys = parseKeys(keysJson, objectMapper);
    }

    /** 便于单元测试直接构造密钥映射。 */
    public MembershipCryptoHelper(String activeKeyId, Map<String, byte[]> keys) {
        this.activeKeyId = activeKeyId == null ? "" : activeKeyId.trim();
        this.keys = keys == null ? Collections.emptyMap() : new HashMap<>(keys);
    }

    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isBlank()) {
            return null;
        }
        byte[] key = requireActiveKey();
        try {
            byte[] iv = new byte[IV_LENGTH];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, iv));
            byte[] cipherBytes = cipher.doFinal(plaintext.trim().getBytes(StandardCharsets.UTF_8));
            ByteBuffer buffer = ByteBuffer.allocate(iv.length + cipherBytes.length);
            buffer.put(iv);
            buffer.put(cipherBytes);
            String payload = Base64.getEncoder().encodeToString(buffer.array());
            return PREFIX + activeKeyId + ":" + payload;
        } catch (Exception ex) {
            throw new BizException(ErrorCode.MEMBERSHIP_LICENSE_KEY_UNAVAILABLE, "激活码加密失败，请检查密钥配置");
        }
    }

    public String decrypt(String encrypted) {
        if (encrypted == null || encrypted.isBlank()) {
            return null;
        }
        if (!encrypted.startsWith(PREFIX)) {
            throw new BizException(ErrorCode.MEMBERSHIP_LICENSE_KEY_UNAVAILABLE, "激活码密文格式不受支持");
        }
        String rest = encrypted.substring(PREFIX.length());
        int sep = rest.indexOf(':');
        if (sep <= 0 || sep >= rest.length() - 1) {
            throw new BizException(ErrorCode.MEMBERSHIP_LICENSE_KEY_UNAVAILABLE, "激活码密文结构损坏");
        }
        String keyId = rest.substring(0, sep);
        byte[] key = keys.get(keyId);
        if (key == null || key.length != KEY_BYTES) {
            throw new BizException(ErrorCode.MEMBERSHIP_LICENSE_KEY_UNAVAILABLE, "缺少对应的激活码解密密钥");
        }
        try {
            byte[] combined = Base64.getDecoder().decode(rest.substring(sep + 1));
            if (combined.length <= IV_LENGTH) {
                throw new BizException(ErrorCode.MEMBERSHIP_LICENSE_KEY_UNAVAILABLE, "激活码密文长度异常");
            }
            byte[] iv = new byte[IV_LENGTH];
            byte[] cipherBytes = new byte[combined.length - IV_LENGTH];
            System.arraycopy(combined, 0, iv, 0, IV_LENGTH);
            System.arraycopy(combined, IV_LENGTH, cipherBytes, 0, cipherBytes.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, iv));
            byte[] plain = cipher.doFinal(cipherBytes);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (BizException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BizException(ErrorCode.MEMBERSHIP_LICENSE_KEY_UNAVAILABLE, "激活码解密失败，请核对密钥");
        }
    }

    /** 加密前提取脱敏末 4 位；原串去空白后长度 <= 8 返回 null（详情展示 ********）。 */
    public static String extractLast4(String plaintext) {
        if (plaintext == null) {
            return null;
        }
        String trimmed = plaintext.trim();
        if (trimmed.length() <= 8) {
            return null;
        }
        return trimmed.substring(trimmed.length() - 4);
    }

    /** 详情页固定掩码（不解密密文）。 */
    public static String formatMask(boolean hasKey, String last4) {
        if (!hasKey) {
            return null;
        }
        return (last4 != null && !last4.isBlank()) ? "****" + last4.trim() : "********";
    }

    private byte[] requireActiveKey() {
        if (activeKeyId.isEmpty() || !keys.containsKey(activeKeyId)) {
            throw new BizException(ErrorCode.MEMBERSHIP_LICENSE_KEY_UNAVAILABLE, "未配置激活码加密密钥，无法保存激活码");
        }
        byte[] key = keys.get(activeKeyId);
        if (key == null || key.length != KEY_BYTES) {
            throw new BizException(ErrorCode.MEMBERSHIP_LICENSE_KEY_UNAVAILABLE, "激活码加密密钥长度必须为 32 字节");
        }
        return key;
    }

    private Map<String, byte[]> parseKeys(String keysJson, ObjectMapper objectMapper) {
        if (keysJson == null || keysJson.isBlank()) {
            return Collections.emptyMap();
        }
        try {
            Map<String, String> raw = objectMapper.readValue(keysJson, new TypeReference<>() {});
            Map<String, byte[]> parsed = new HashMap<>();
            for (Map.Entry<String, String> entry : raw.entrySet()) {
                if (entry.getKey() == null || entry.getKey().isBlank() || entry.getValue() == null) {
                    continue;
                }
                byte[] decoded = Base64.getDecoder().decode(entry.getValue().trim());
                if (decoded.length == KEY_BYTES) {
                    parsed.put(entry.getKey().trim(), decoded);
                }
            }
            return parsed;
        } catch (Exception ex) {
            return Collections.emptyMap();
        }
    }
}

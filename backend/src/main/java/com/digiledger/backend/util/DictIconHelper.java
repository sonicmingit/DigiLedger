package com.digiledger.backend.util;

import com.digiledger.backend.common.BizException;
import com.digiledger.backend.common.ErrorCode;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 品牌与平台字典图标值规范化工具。
 *
 * <p>单字段同时兼容两类图标来源：内置预设图标（格式为 {@code preset:brand/<slug>} 或
 * {@code preset:platform/<slug>}）与自定义图片（本地对象存储相对 {@code objectKey} 或合法的
 * {@code http/https} 外链 URL）。本地对象在落库时统一规范为安全 {@code objectKey}，响应时统一转换为
 * 同源 {@code /oss/{bucket}/{objectKey}} 代理地址。</p>
 */
@Component
public class DictIconHelper {

    /** 内置图标前缀。 */
    public static final String PRESET_PREFIX = "preset:";

    /** 自定义字典图标在对象存储中的目录前缀。 */
    public static final String DICT_ICON_OBJECT_PREFIX = "dict-icons/";

    /** 合法的内置图标标识正则，支持 brand / platform / membership / use-platform / quick-login 分组与小写字母数字短横线。 */
    private static final Pattern PRESET_PATTERN = Pattern.compile("^preset:(brand|platform|membership|use-platform|quick-login)/[a-z0-9-]+$");

    private final StoragePathHelper storagePathHelper;

    public DictIconHelper(StoragePathHelper storagePathHelper) {
        this.storagePathHelper = storagePathHelper;
    }

    /**
     * 将前端提交的图标值规范化为数据库落库格式。
     *
     * @param rawIcon       前端传入的图标标识或路径，可为空
     * @param expectedGroup 期望的内置图标分组（{@code "brand"} 或 {@code "platform"}）
     * @return 规范化后的落库值；空值或空白字符串返回 {@code null}
     * @throws BizException 当预设格式不合法、分组不匹配、包含不安全协议或对象路径非法时抛出参数校验异常
     */
    public String normalizeForStorage(String rawIcon, String expectedGroup) {
        if (rawIcon == null) {
            return null;
        }
        String trimmed = rawIcon.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (isPresetIcon(trimmed)) {
            String normalizedPreset = trimmed.toLowerCase(Locale.ROOT);
            if (!PRESET_PATTERN.matcher(normalizedPreset).matches()) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "内置图标标识格式不合法");
            }
            if (expectedGroup != null && !normalizedPreset.startsWith(PRESET_PREFIX + expectedGroup + "/")) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "内置图标分组与当前字典类型不匹配");
            }
            return normalizedPreset;
        }
        if (trimmed.startsWith("//")) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "不支持省略协议的图标地址");
        }
        if (isHttpUrl(trimmed)) {
            URI uri = parseValidHttpUri(trimmed);
            String stored = storagePathHelper.toStoredReference(trimmed);
            if (stored != null && !isHttpUrl(stored)) {
                return requireSafeObjectKey(stripQueryAndFragment(stored));
            }
            return uri.toASCIIString();
        }
        if (hasUriScheme(trimmed)) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "不支持该图标地址协议");
        }
        String cleanPath = stripQueryAndFragment(trimmed);
        String objectKey = storagePathHelper.toObjectKey(cleanPath);
        return requireSafeObjectKey(objectKey);
    }

    /**
     * 将数据库保存的图标值转换为接口返回格式。
     *
     * @param storedIcon 数据库中保存的图标值
     * @return 内置标识与合法外链原样返回，本地对象键转换为同源代理 URL
     */
    public String toDisplayValue(String storedIcon) {
        return toDisplayValue(storedIcon, this.storagePathHelper);
    }

    /**
     * 静态复用入口，供仅持有 {@link StoragePathHelper} 的服务直接格式化图标值。
     *
     * @param storedIcon        数据库中保存的图标值
     * @param storagePathHelper 对象存储路径转换工具
     * @return 规范化后的展示值
     */
    public static String toDisplayValue(String storedIcon, StoragePathHelper storagePathHelper) {
        if (storedIcon == null) {
            return null;
        }
        String trimmed = storedIcon.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (isPresetIcon(trimmed)) {
            return trimmed;
        }
        if (storagePathHelper == null) {
            return trimmed;
        }
        return storagePathHelper.toBrowserUrl(trimmed);
    }

    /**
     * 从数据库保存的图标值中提取本地 MinIO 对象键，供附件清理任务保护活跃图标。
     *
     * <p>内置预设标识与指向第三方域名的外部 HTTP(S) URL 返回 {@code null}；
     * 本地相对对象键、同源 {@code /oss/...} 路径以及指向当前已配置对象存储地址的 URL
     * 会统一剥离查询串与片段后返回规范化对象键。</p>
     *
     * @param storedIcon 数据库中保存的图标值
     * @return 规范化后的 MinIO 对象键；非本地对象返回 {@code null}
     */
    public String extractOssObjectKey(String storedIcon) {
        if (storedIcon == null) {
            return null;
        }
        String trimmed = storedIcon.trim();
        if (trimmed.isEmpty() || isPresetIcon(trimmed)) {
            return null;
        }
        if (isHttpUrl(trimmed) || trimmed.startsWith("//")) {
            String storedRef = storagePathHelper.toStoredReference(trimmed);
            if (storedRef == null || isHttpUrl(storedRef) || storedRef.startsWith("//")) {
                return null;
            }
            return normalizeSafeObjectKeyOrNull(stripQueryAndFragment(storedRef));
        }
        if (hasUriScheme(trimmed)) {
            return null;
        }
        String objectKey = storagePathHelper.toObjectKey(stripQueryAndFragment(trimmed));
        return normalizeSafeObjectKeyOrNull(objectKey);
    }

    /**
     * 判断图标值是否为内置预设标识。
     *
     * @param icon 图标值
     * @return 以 {@code preset:}（忽略大小写）开头则返回 {@code true}
     */
    public static boolean isPresetIcon(String icon) {
        return icon != null && icon.regionMatches(true, 0, PRESET_PREFIX, 0, PRESET_PREFIX.length());
    }

    private String requireSafeObjectKey(String candidate) {
        String normalized = normalizeSafeObjectKeyOrNull(candidate);
        if (normalized == null) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "图标对象存储路径不合法");
        }
        return normalized;
    }

    private String normalizeSafeObjectKeyOrNull(String candidate) {
        if (candidate == null) {
            return null;
        }
        String normalized = candidate.startsWith("/") ? candidate.substring(1) : candidate;
        if (normalized.isBlank() || normalized.startsWith("/") || normalized.indexOf('\0') >= 0
                || normalized.indexOf('\\') >= 0) {
            return null;
        }
        for (String segment : normalized.split("/", -1)) {
            if (segment.isEmpty() || ".".equals(segment) || "..".equals(segment)) {
                return null;
            }
        }
        return normalized;
    }

    private String stripQueryAndFragment(String value) {
        int end = value.length();
        int queryIdx = value.indexOf('?');
        if (queryIdx >= 0 && queryIdx < end) {
            end = queryIdx;
        }
        int hashIdx = value.indexOf('#');
        if (hashIdx >= 0 && hashIdx < end) {
            end = hashIdx;
        }
        return value.substring(0, end);
    }

    private URI parseValidHttpUri(String value) {
        try {
            URI uri = URI.create(value);
            if (uri.getScheme() == null
                    || !("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null || uri.getHost().isBlank()) {
                throw new BizException(ErrorCode.VALIDATION_ERROR, "图标链接格式不合法");
            }
            return uri;
        } catch (IllegalArgumentException ex) {
            throw new BizException(ErrorCode.VALIDATION_ERROR, "图标链接格式不合法");
        }
    }

    private boolean isHttpUrl(String value) {
        return value.regionMatches(true, 0, "http://", 0, "http://".length())
                || value.regionMatches(true, 0, "https://", 0, "https://".length());
    }

    private boolean hasUriScheme(String value) {
        int colonIndex = value.indexOf(':');
        if (colonIndex <= 0) {
            return false;
        }
        for (int index = 0; index < colonIndex; index++) {
            char ch = value.charAt(index);
            if (!(Character.isLetterOrDigit(ch) || ch == '+' || ch == '-' || ch == '.')) {
                return false;
            }
        }
        return true;
    }
}

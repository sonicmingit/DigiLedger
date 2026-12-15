package com.digiledger.backend.util;

import com.digiledger.backend.model.dto.asset.AssetSpecItemDTO;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 物品配置规格列表与纯文本存储格式之间的双向编解码工具。
 *
 * <p>数据库仍复用 {@code specifications} TEXT 字段，按行存储「参数名：参数值」；
 * 对于历史纯文本段落或无冒号行，解析为 {@code label = ""}、{@code value = 原文}，
 * 做到零结构破坏且完整保留历史内容。</p>
 */
public final class AssetSpecificationCodec {

    /** 匹配「参数名：参数值」或「参数名: 参数值」，避免误判 URL（http://）或纯数字比例（16:9）。 */
    private static final Pattern KEY_VALUE_LINE = Pattern.compile("^([^：:\\r\\n]{1,28})\\s*[：:]\\s*(.+)$");
    private static final Pattern PURE_NUMBER_OR_PROTOCOL = Pattern.compile("^(?:https?|ftp|\\d+(?:\\.\\d+)?)$", Pattern.CASE_INSENSITIVE);

    private AssetSpecificationCodec() {
    }

    /**
     * 将结构化规格列表序列化为规范多行文本，写入数据库 {@code specifications} 字段。
     */
    public static String format(List<AssetSpecItemDTO> items) {
        if (items == null) {
            return null;
        }
        List<String> lines = new ArrayList<>();
        for (AssetSpecItemDTO item : items) {
            if (item == null) {
                continue;
            }
            String label = sanitizeSingleLine(item.getLabel());
            String value = sanitizeSingleLine(item.getValue());
            if (!StringUtils.hasText(value)) {
                continue;
            }
            lines.add(StringUtils.hasText(label) ? label + "：" + value : value);
        }
        return String.join("\n", lines);
    }

    /**
     * 将存储的 {@code specifications} 文本解析为结构化规格列表，兼容历史纯文本。
     */
    public static List<AssetSpecItemDTO> parse(String specifications) {
        if (!StringUtils.hasText(specifications)) {
            return List.of();
        }
        String[] rawLines = specifications.split("\\r?\\n");
        List<AssetSpecItemDTO> result = new ArrayList<>();
        for (String rawLine : rawLines) {
            String line = rawLine == null ? "" : rawLine.trim();
            if (line.isEmpty()) {
                continue;
            }
            // 兼容用户手写 Markdown 无序列表前缀（- / * / •）
            String normalized = line.replaceFirst("^(?:[-*•]\\s+)", "").trim();
            if (normalized.isEmpty()) {
                continue;
            }
            Matcher matcher = KEY_VALUE_LINE.matcher(normalized);
            if (matcher.matches()) {
                String label = matcher.group(1).trim();
                String value = matcher.group(2).trim();
                if (!value.startsWith("//") && !PURE_NUMBER_OR_PROTOCOL.matcher(label).matches()) {
                    result.add(new AssetSpecItemDTO(label, value));
                    continue;
                }
            }
            result.add(new AssetSpecItemDTO("", normalized));
        }
        return result;
    }

    private static String sanitizeSingleLine(String text) {
        if (text == null) {
            return "";
        }
        return text.replaceAll("[\\r\\n]+", " ").trim();
    }
}

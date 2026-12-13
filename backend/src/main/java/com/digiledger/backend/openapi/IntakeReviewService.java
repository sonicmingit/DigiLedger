package com.digiledger.backend.openapi;

import com.digiledger.backend.mapper.AssetMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class IntakeReviewService {
    private static final Pattern MEDIA = Pattern.compile(
            "(?i)^(?:/oss/|uploads/|data:image/)|\\.(?:jpe?g|png|gif|webp|heic)(?:[?#].*)?$");
    private final AssetMapper assets;
    private final ObjectMapper json;

    public IntakeReviewService(AssetMapper assets, ObjectMapper json) {
        this.assets = assets;
        this.json = json;
    }

    public Page inspect(String keyword, long afterId, int pageSize) {
        var rows = assets.inspectAssets(keyword == null ? null : keyword.trim(), afterId, pageSize + 1);
        var items = rows.stream().limit(pageSize).map(this::review).toList();
        Long next = rows.size() > pageSize ? items.get(pageSize - 1).id() : null;
        return new Page(items, next);
    }

    private Item review(AssetMapper.IntakeRow row) {
        List<String> issues = new ArrayList<>();
        if (row.primaryCount() == 0) issues.add("缺主购");
        if (row.primaryCount() > 1) issues.add("多条主购");
        if (row.missingWarranty()) issues.add("缺质保");
        if ("已出售".equals(row.status()) && !row.hasAssetSale()) issues.add("缺整机出售记录");
        if (row.hasAssetSale() && !"已出售".equals(row.status())) issues.add("核对出售状态");
        if (row.pendingNote()) issues.add("备注含待补");
        if (row.missingCover()) issues.add("缺封面");
        if (row.missingSpecs()) issues.add("缺规格");
        checkLinks(row.relatedLinks(), issues);
        return new Item(row.id(), row.name(), row.model(), row.status(), issues);
    }

    private void checkLinks(String raw, List<String> issues) {
        if (raw == null || raw.isBlank()) {
            issues.add("缺网页链接");
            return;
        }
        try {
            var links = json.readTree(raw);
            if (!links.isArray()) {
                issues.add("核对链接格式");
                return;
            }
            boolean hasPage = false;
            boolean hasMedia = false;
            for (var link : links) {
                String url = link.path("url").asText("").trim();
                if (MEDIA.matcher(url).find()) hasMedia = true;
                else if (url.startsWith("https://") || url.startsWith("http://")) hasPage = true;
            }
            if (hasMedia) issues.add("疑似附件混入链接");
            if (!hasPage) issues.add("缺网页链接");
        } catch (JsonProcessingException ex) {
            issues.add("核对链接格式");
        }
    }

    public record Item(long id, String name, String model, String status, List<String> issues) {}
    public record Page(List<Item> records, Long nextAfterId) {}
}

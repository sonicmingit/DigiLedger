package com.digiledger.backend.openapi;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.zip.ZipInputStream;
import static org.junit.jupiter.api.Assertions.*;

class AgentResourcesTest {
    @Test void downloadableBundleContainsUsableSkillClientAndDocumentedContract() throws Exception {
        var resources = new AgentResourcesController();
        byte[] body = resources.skill().getBody();
        assertNotNull(body);
        var files = new HashSet<String>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(body))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                files.add(entry.getName());
                byte[] resource = zip.readAllBytes();
                String content = new String(resource, StandardCharsets.UTF_8);
                if (entry.getName().equals("sonic-svc-digiledger/references/intake.md")) {
                    assertArrayEquals(resources.intake().getBody(), resource);
                }
                if (entry.getName().endsWith("SKILL.md")) {
                    assertEquals(java.util.List.of("---", "name: sonic-svc-数码账本"), content.lines().limit(2).toList());
                }
                if (entry.getName().endsWith("openapi.json")) {
                    var spec = new ObjectMapper().readTree(content);
                    assertEquals("bearer", spec.at("/components/securitySchemes/bearerAuth/scheme").asText());
                    assertTrue(spec.at("/components/schemas/AssetCreate/required").toString().contains("categoryId"));
                    var properties = spec.at("/components/schemas/AssetPatch/properties");
                    var fields = new HashSet<String>(); properties.fieldNames().forEachRemaining(fields::add);
                    assertEquals(OpenAssetService.FIELDS, fields);
                    assertFalse(properties.has("purchases"));
                }
            }
        }
        assertEquals(java.util.Set.of("sonic-svc-digiledger/SKILL.md", "sonic-svc-digiledger/scripts/digiledger.py",
                "sonic-svc-digiledger/references/api.md", "sonic-svc-digiledger/references/mcp.md", "sonic-svc-digiledger/references/openapi.json",
                "sonic-svc-digiledger/references/intake.md", "sonic-svc-digiledger/CHANGELOG.md",
                "sonic-svc-digiledger/agents/openai.yaml"), files);
    }
}

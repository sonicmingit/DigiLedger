package com.digiledger.backend.openapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/** Request schemas shared by REST and MCP. */
@Component
public class AgentInput {
    private final ObjectMapper json;
    private final JsonNode spec;

    public AgentInput(ObjectMapper json) throws IOException {
        this.json = json;
        try (var input = new ClassPathResource("agent-skill/sonic-svc-digiledger/references/openapi.json").getInputStream()) {
            this.spec = json.readTree(input);
        }
    }

    ObjectNode objectSchema() {
        ObjectNode schema = json.createObjectNode().put("type", "object").put("additionalProperties", false);
        schema.putObject("properties");
        return schema;
    }

    ObjectNode schema(String name) {
        return (ObjectNode) resolve(spec.path("components").path("schemas").path(name), spec);
    }

    ObjectNode parameters(String path, String method) {
        var schema = objectSchema();
        var resource = spec.path("paths").path(path);
        addParameters(schema, resource.path("parameters"));
        addParameters(schema, resource.path(method).path("parameters"));
        return schema;
    }

    private void addParameters(ObjectNode schema, JsonNode parameters) {
        for (JsonNode parameter : parameters) {
            String name = parameter.path("name").asText();
            schema.withObject("/properties").set(name, resolve(parameter.path("schema"), spec));
            if (parameter.path("required").asBoolean()) schema.withArray("required").add(name);
        }
    }

    /** Inline local OpenAPI references and translate nullable to JSON Schema unions. */
    private JsonNode resolve(JsonNode source, JsonNode spec) {
        if (source.has("$ref")) return resolve(spec.at(source.path("$ref").asText().substring(1)), spec);
        if (source.isArray()) {
            var result = json.createArrayNode(); source.forEach(item -> result.add(resolve(item, spec))); return result;
        }
        if (!source.isObject()) return source.deepCopy();
        ObjectNode result = json.createObjectNode();
        source.fields().forEachRemaining(entry -> {
            if (!"nullable".equals(entry.getKey())) result.set(entry.getKey(), resolve(entry.getValue(), spec));
        });
        if (source.path("nullable").asBoolean()) result.putArray("type").add(source.path("type").asText()).add("null");
        if ("object".equals(source.path("type").asText())) result.put("additionalProperties", false);
        return result;
    }

    /** Validate advertised types before Jackson can coerce strings, booleans or overflowing numbers. */
    void validate(JsonNode value, JsonNode schema, String path) {
        JsonNode type = schema.path("type");
        List<String> types = new ArrayList<>();
        if (type.isArray()) type.forEach(t -> types.add(t.asText())); else types.add(type.asText());
        boolean valid = types.stream().anyMatch(t -> switch (t) {
            case "null" -> value.isNull();
            case "object" -> value.isObject();
            case "array" -> value.isArray();
            case "string" -> value.isTextual();
            case "integer" -> value.isIntegralNumber() && value.canConvertToLong()
                    && (!"int32".equals(schema.path("format").asText()) || value.canConvertToInt());
            case "number" -> value.isNumber();
            case "boolean" -> value.isBoolean();
            default -> false;
        });
        if (!valid) throw new IllegalArgumentException(path + " 类型无效");
        if (value.isNull()) return;
        if (schema.has("enum")) {
            boolean allowed = false;
            for (JsonNode option : schema.get("enum")) if (option.equals(value)) allowed = true;
            if (!allowed) throw new IllegalArgumentException(path + " 值不在允许范围内");
        }
        if (value.isObject()) {
            for (JsonNode key : schema.path("required")) if (!value.has(key.asText())) throw new IllegalArgumentException(path + "." + key.asText() + " 必填");
            if (value.size() < schema.path("minProperties").asInt(0)) throw new IllegalArgumentException(path + " 不能为空");
            value.fields().forEachRemaining(entry -> {
                JsonNode property = schema.path("properties").get(entry.getKey());
                if (property == null) throw new IllegalArgumentException(path + " 不支持字段：" + entry.getKey());
                validate(entry.getValue(), property, path + "." + entry.getKey());
            });
        }
        if (value.isArray()) {
            if (value.size() < schema.path("minItems").asInt(0)) throw new IllegalArgumentException(path + " 项数不足");
            if (value.size() > schema.path("maxItems").asInt(Integer.MAX_VALUE)) throw new IllegalArgumentException(path + " 项数过多");
            value.forEach(item -> validate(item, schema.path("items"), path + "[]"));
        }
        if (value.isNumber() && ((schema.has("minimum") && value.decimalValue().compareTo(schema.get("minimum").decimalValue()) < 0)
                || (schema.has("maximum") && value.decimalValue().compareTo(schema.get("maximum").decimalValue()) > 0))) {
            throw new IllegalArgumentException(path + " 超出允许范围");
        }
        if (value.isTextual()) {
            try {
                switch (schema.path("format").asText()) {
                    case "date" -> LocalDate.parse(value.textValue());
                    case "date-time" -> OffsetDateTime.parse(value.textValue());
                    default -> { }
                }
            } catch (DateTimeParseException ex) {
                throw new IllegalArgumentException(path + " 日期格式无效");
            }
        }
        if (value.isTextual() && (value.textValue().length() < schema.path("minLength").asInt(0)
                || value.textValue().length() > schema.path("maxLength").asInt(Integer.MAX_VALUE))) {
            throw new IllegalArgumentException(path + " 长度无效");
        }
    }
}

package com.papergen.document;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.papergen.domain.PaperType;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

@Component
public class TemplateStructureCodec {
    private static final Set<String> NODE_FIELDS = Set.of(
            "key", "title", "required", "editable", "maxLevel", "children");
    private static final int MAX_DEPTH = 3;
    private static final int MAX_NODES = 200;
    private static final List<NodeContract> FORMAL_COURSE_STRUCTURE = List.of(
            node("cover", true, false),
            node("report_summary", true, false,
                    node("summary_methods", true, true),
                    node("summary_best_performance", true, true),
                    node("summary_word_count", true, true),
                    node("summary_code_lines", true, true)),
            node("body", true, false,
                    node("report_body", true, true)),
            node("references", false, false));
    private final ObjectMapper objectMapper;

    public TemplateStructureCodec(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public JsonNode normalize(JsonNode input) {
        JsonNode nodes = unwrap(input);
        if (nodes == null || !nodes.isArray() || nodes.isEmpty()) {
            throw new TemplateValidationException("模板章节结构不能为空");
        }
        ArrayNode result = objectMapper.createArrayNode();
        Set<String> keys = new HashSet<>();
        int[] count = {0};
        normalizeNodes(nodes, result, keys, 1, count);
        return result;
    }

    public JsonNode normalize(String json) {
        try {
            return normalize(objectMapper.readTree(json));
        } catch (JsonProcessingException exception) {
            throw new TemplateValidationException("模板章节结构必须是合法 JSON", exception);
        }
    }

    public void validateRequiredSections(JsonNode normalized, PaperType paperType) {
        Set<String> keys = new HashSet<>();
        collectKeys(normalized, keys);
        if (paperType == PaperType.course && keys.contains("report_summary")) {
            validateFormalCourseNodes(normalized, FORMAL_COURSE_STRUCTURE, "structure");
            return;
        }
        List<String> required = requiredSections(paperType);
        for (String key : required) {
            if (!keys.contains(key)) {
                throw new TemplateValidationException("模板缺少固定章节 " + key);
            }
        }
    }

    private static List<String> requiredSections(PaperType paperType) {
        if (paperType == PaperType.course) {
            // 西南财经大学课程论文封面模板：题目/作者在封面，正文含摘要、关键词、正文、参考文献
            return List.of("cover", "abstract_zh", "keywords_zh", "body", "references");
        }
        return List.of("cover", "originality", "abstract_zh", "keywords_zh", "abstract_en",
                "keywords_en", "toc", "body", "references", "appendix", "acknowledgements", "back_cover");
    }

    private static void validateFormalCourseNodes(JsonNode actual,
                                                  List<NodeContract> expected,
                                                  String path) {
        if (actual == null || !actual.isArray() || actual.size() != expected.size()) {
            throw new TemplateValidationException(path + " must contain exactly " + expectedKeys(expected));
        }
        for (int index = 0; index < expected.size(); index++) {
            JsonNode node = actual.get(index);
            NodeContract contract = expected.get(index);
            String nodePath = path + "[" + index + "]";
            if (!node.isObject() || !contract.key().equals(node.path("key").asText())) {
                throw new TemplateValidationException(nodePath + " must be " + contract.key());
            }
            if (node.path("required").asBoolean() != contract.required()
                    || node.path("editable").asBoolean() != contract.editable()) {
                throw new TemplateValidationException(contract.key() + " required/editable semantics are fixed");
            }
            JsonNode children = node.get("children");
            if (contract.children().isEmpty()) {
                if (children != null && (!children.isArray() || !children.isEmpty())) {
                    throw new TemplateValidationException(contract.key() + " cannot contain child nodes");
                }
            } else {
                validateFormalCourseNodes(children, contract.children(), contract.key() + ".children");
            }
        }
    }

    private static String expectedKeys(List<NodeContract> contracts) {
        return contracts.stream().map(NodeContract::key).toList().toString();
    }

    private static NodeContract node(String key,
                                     boolean required,
                                     boolean editable,
                                     NodeContract... children) {
        return new NodeContract(key, required, editable, List.of(children));
    }

    private record NodeContract(String key, boolean required, boolean editable, List<NodeContract> children) {}

    private JsonNode unwrap(JsonNode input) {
        if (input == null || input.isNull()) return null;
        if (input.isArray()) return input;
        if (!input.isObject()) throw new TemplateValidationException("模板章节结构必须是数组");
        for (String name : new String[]{"chapters", "sections", "structure"}) {
            JsonNode candidate = input.get(name);
            if (candidate != null) return candidate;
        }
        throw new TemplateValidationException("模板章节结构必须包含 chapters");
    }

    private void normalizeNodes(JsonNode source,
                                ArrayNode target,
                                Set<String> keys,
                                int depth,
                                int[] count) {
        if (depth > MAX_DEPTH) throw new TemplateValidationException("模板章节层级不能超过 " + MAX_DEPTH + " 级");
        for (JsonNode node : source) {
            if (!node.isObject()) throw new TemplateValidationException("每个模板章节必须是对象");
            if (++count[0] > MAX_NODES) throw new TemplateValidationException("模板章节数量不能超过 " + MAX_NODES);
            rejectUnknown(node);
            String key = requiredText(node, "key", 64);
            if (!key.matches("[A-Za-z0-9_-]+")) throw new TemplateValidationException("章节 key 格式无效: " + key);
            if (!keys.add(key)) throw new TemplateValidationException("章节 key 重复: " + key);
            String title = requiredText(node, "title", 200);
            int maxLevel = node.has("maxLevel") ? integral(node.get("maxLevel"), "maxLevel", 1, 3) : 3;

            ObjectNode normalized = objectMapper.createObjectNode();
            normalized.put("key", key);
            normalized.put("title", title);
            normalized.put("required", booleanValue(node, "required", false));
            normalized.put("editable", booleanValue(node, "editable", true));
            normalized.put("maxLevel", maxLevel);
            JsonNode children = node.get("children");
            if (children != null && !children.isNull()) {
                if (!children.isArray()) throw new TemplateValidationException("children 必须是数组");
                ArrayNode normalizedChildren = normalized.putArray("children");
                normalizeNodes(children, normalizedChildren, keys, depth + 1, count);
            }
            target.add(normalized);
        }
    }

    private static void rejectUnknown(JsonNode node) {
        Iterator<String> fields = node.fieldNames();
        while (fields.hasNext()) {
            String field = fields.next();
            if (!NODE_FIELDS.contains(field)) throw new TemplateValidationException("章节包含未知字段 " + field);
        }
    }

    private static String requiredText(JsonNode node, String field, int maxLength) {
        JsonNode value = node.get(field);
        if (value == null || !value.isTextual() || value.asText().isBlank() || value.asText().length() > maxLength) {
            throw new TemplateValidationException("章节 " + field + " 无效");
        }
        return value.asText().trim();
    }

    private static boolean booleanValue(JsonNode node, String field, boolean defaults) {
        if (!node.has(field) || node.get(field).isNull()) return defaults;
        if (!node.get(field).isBoolean()) throw new TemplateValidationException(field + " 必须是布尔值");
        return node.get(field).asBoolean();
    }

    private static int integral(JsonNode node, String field, int min, int max) {
        if (!node.isIntegralNumber() || node.asInt() < min || node.asInt() > max) {
            throw new TemplateValidationException(field + " 超出允许范围");
        }
        return node.asInt();
    }

    private static void collectKeys(JsonNode nodes, Set<String> keys) {
        for (JsonNode node : nodes) {
            keys.add(node.path("key").asText());
            JsonNode children = node.get("children");
            if (children != null && children.isArray()) collectKeys(children, keys);
        }
    }
}

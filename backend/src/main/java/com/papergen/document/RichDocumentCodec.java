package com.papergen.document;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class RichDocumentCodec {
    public static final int MAX_JSON_LENGTH = 1_000_000;
    private static final int MAX_DEPTH = 16;
    private static final int MAX_NODES = 20_000;

    private static final Set<String> NODE_TYPES = Set.of(
            "doc", "paragraph", "heading", "text", "hardBreak", "image", "citation",
            "table", "tableRow", "tableHeader", "tableCell",
            "bulletList", "orderedList", "listItem");
    private static final Set<String> MARK_TYPES = Set.of("bold", "italic");
    private static final Set<String> TEXT_ALIGNMENTS = Set.of("left", "center", "right", "justify");
    private static final Set<String> IMAGE_ALIGNMENTS = Set.of("left", "center", "right");
    private static final Set<String> TABLE_STYLES = Set.of("grid", "three-line");
    private static final Map<String, Set<String>> ATTRIBUTES = Map.ofEntries(
            Map.entry("doc", Set.of()),
            Map.entry("paragraph", Set.of("textAlign", "firstLineIndent")),
            Map.entry("heading", Set.of("level", "textAlign")),
            Map.entry("text", Set.of()),
            Map.entry("hardBreak", Set.of()),
            Map.entry("image", Set.of("resourceId", "caption", "alignment", "widthPercent")),
            Map.entry("citation", Set.of("referenceId")),
            Map.entry("table", Set.of("tableStyle", "caption")),
            Map.entry("tableRow", Set.of()),
            Map.entry("tableHeader", Set.of("colspan", "rowspan", "colwidth", "align")),
            Map.entry("tableCell", Set.of("colspan", "rowspan", "colwidth", "align")),
            Map.entry("bulletList", Set.of()),
            Map.entry("orderedList", Set.of("start")),
            Map.entry("listItem", Set.of()));

    private final ObjectMapper objectMapper;

    public RichDocumentCodec(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String normalize(String contentJson, String legacyText) {
        if (contentJson == null || contentJson.isBlank()) {
            return fromPlainText(legacyText);
        }
        if (contentJson.length() > MAX_JSON_LENGTH) {
            throw new RichDocumentValidationException("Rich document is too large");
        }
        try {
            JsonNode root = objectMapper.readTree(contentJson);
            validate(root);
            return objectMapper.writeValueAsString(root);
        } catch (RichDocumentValidationException exception) {
            throw exception;
        } catch (JsonProcessingException exception) {
            throw new RichDocumentValidationException("Rich document must be valid JSON", exception);
        }
    }

    public String fromPlainText(String text) {
        String normalizedText = text == null ? "" : text.replace("\r\n", "\n").replace('\r', '\n');
        ObjectNode root = objectMapper.createObjectNode();
        root.put("type", "doc");
        ArrayNode content = root.putArray("content");
        String[] blocks = normalizedText.split("\n\n", -1);
        for (int index = 0; index < blocks.length; index++) {
            if (index > 0) {
                content.add(emptyParagraph());
            }
            if (!blocks[index].isEmpty() || blocks.length == 1 || index == blocks.length - 1) {
                content.add(paragraph(blocks[index]));
            }
        }
        if (content.isEmpty()) {
            content.add(emptyParagraph());
        }
        try {
            return objectMapper.writeValueAsString(root);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not create rich document", exception);
        }
    }

    public String toPlainText(String contentJson) {
        JsonNode root = parseValidated(contentJson);
        List<String> blocks = new ArrayList<>();
        for (JsonNode child : root.path("content")) {
            blocks.add(nodeText(child));
        }
        return String.join("\n", blocks);
    }

    public boolean containsOnlyTextBlocks(String contentJson) {
        JsonNode root = parseValidated(contentJson);
        for (JsonNode child : root.path("content")) {
            String type = child.path("type").asText();
            if (!"paragraph".equals(type) && !"heading".equals(type)) return false;
            for (JsonNode inline : child.path("content")) {
                if (!Set.of("text", "citation", "hardBreak").contains(inline.path("type").asText())) {
                    return false;
                }
            }
        }
        return true;
    }

    public Set<Long> resourceIds(String contentJson) {
        return collectIds(parseValidated(contentJson), "image", "resourceId");
    }

    public Set<Long> referenceIds(String contentJson) {
        return collectIds(parseValidated(contentJson), "citation", "referenceId");
    }

    public List<CitationOccurrence> citationOccurrences(String contentJson) {
        JsonNode root = parseValidated(contentJson);
        List<CitationOccurrence> result = new ArrayList<>();
        collectCitationOccurrences(root, "", result);
        return result;
    }

    private JsonNode parseValidated(String contentJson) {
        if (contentJson == null || contentJson.isBlank()) {
            throw new RichDocumentValidationException("Rich document must be valid JSON");
        }
        if (contentJson.length() > MAX_JSON_LENGTH) {
            throw new RichDocumentValidationException("Rich document is too large");
        }
        try {
            JsonNode root = objectMapper.readTree(contentJson);
            validate(root);
            return root;
        } catch (RichDocumentValidationException exception) {
            throw exception;
        } catch (JsonProcessingException exception) {
            throw new RichDocumentValidationException("Rich document must be valid JSON", exception);
        }
    }

    private void validate(JsonNode root) {
        if (root == null || !root.isObject() || !"doc".equals(root.path("type").asText())
                || !root.has("content") || !root.path("content").isArray()) {
            throw new RichDocumentValidationException("Rich document root must be a doc with content");
        }
        int[] count = {0};
        validateNode(root, null, 0, count);
    }

    private void validateNode(JsonNode node, String parentType, int depth, int[] count) {
        if (!node.isObject()) {
            throw new RichDocumentValidationException("Every rich document node must be an object");
        }
        if (depth > MAX_DEPTH || ++count[0] > MAX_NODES) {
            throw new RichDocumentValidationException("Rich document is too complex");
        }
        String type = node.path("type").asText("");
        if (!NODE_TYPES.contains(type)) {
            throw new RichDocumentValidationException("Unsupported node type: " + type);
        }
        rejectUnknownNodeFields(node, type);
        validateAttributes(type, node.get("attrs"));
        validateMarks(node.get("marks"));
        validateParent(type, parentType);

        JsonNode content = node.get("content");
        if (content != null && !content.isArray()) {
            throw new RichDocumentValidationException(type + ".content must be an array");
        }
        if ("text".equals(type)) {
            if (!node.has("text") || !node.path("text").isTextual()) {
                throw new RichDocumentValidationException("text node must contain text");
            }
            if (content != null) {
                throw new RichDocumentValidationException("text node cannot contain children");
            }
            return;
        }
        if (content != null) {
            for (JsonNode child : content) {
                validateNode(child, type, depth + 1, count);
            }
        }
    }

    private static void rejectUnknownNodeFields(JsonNode node, String type) {
        Set<String> allowed = "text".equals(type)
                ? Set.of("type", "text", "marks")
                : Set.of("type", "attrs", "content", "marks");
        Iterator<String> names = node.fieldNames();
        while (names.hasNext()) {
            String field = names.next();
            if (!allowed.contains(field)) {
                throw new RichDocumentValidationException("Unsupported field on " + type + ": " + field);
            }
        }
    }

    private static void validateAttributes(String type, JsonNode attrs) {
        if (attrs == null || attrs.isNull()) {
            validateRequiredAttributes(type, null);
            return;
        }
        if (!attrs.isObject()) {
            throw new RichDocumentValidationException(type + ".attrs must be an object");
        }
        Iterator<String> names = attrs.fieldNames();
        while (names.hasNext()) {
            String name = names.next();
            if (!ATTRIBUTES.get(type).contains(name)) {
                throw new RichDocumentValidationException("Unsupported attribute on " + type + ": " + name);
            }
        }
        validateRequiredAttributes(type, attrs);
        validateOptionalAttributes(type, attrs);
    }

    private static void validateRequiredAttributes(String type, JsonNode attrs) {
        if ("heading".equals(type)) {
            int level = integerAttribute(attrs, "level", -1);
            if (level < 1 || level > 3) {
                throw new RichDocumentValidationException("heading.level must be between 1 and 3");
            }
        }
        if ("image".equals(type)) {
            if (longAttribute(attrs, "resourceId", 0) <= 0) {
                throw new RichDocumentValidationException("image.resourceId must be positive");
            }
        }
        if ("citation".equals(type)) {
            if (longAttribute(attrs, "referenceId", 0) <= 0) {
                throw new RichDocumentValidationException("citation.referenceId must be positive");
            }
        }
        if ("orderedList".equals(type)) {
            int start = integerAttribute(attrs, "start", 1);
            if (start < 1 || start > 1_000_000) {
                throw new RichDocumentValidationException("orderedList.start must be between 1 and 1000000");
            }
        }
    }

    private static void validateOptionalAttributes(String type, JsonNode attrs) {
        if (attrs == null) {
            return;
        }
        if (("paragraph".equals(type) || "heading".equals(type)) && attrs.hasNonNull("textAlign")
                && !TEXT_ALIGNMENTS.contains(attrs.path("textAlign").asText())) {
            throw new RichDocumentValidationException(type + ".textAlign is invalid");
        }
        if ("paragraph".equals(type) && attrs.has("firstLineIndent")) {
            double indent = attrs.path("firstLineIndent").asDouble(-1);
            if (!attrs.path("firstLineIndent").isNumber() || indent < 0 || indent > 20) {
                throw new RichDocumentValidationException("paragraph.firstLineIndent must be between 0 and 20");
            }
        }
        if ("image".equals(type)) {
            if (attrs.has("alignment") && !IMAGE_ALIGNMENTS.contains(attrs.path("alignment").asText())) {
                throw new RichDocumentValidationException("image.alignment is invalid");
            }
            int width = integerAttribute(attrs, "widthPercent", 100);
            if (width < 10 || width > 100) {
                throw new RichDocumentValidationException("image.widthPercent must be between 10 and 100");
            }
            validateShortText(attrs, "caption", 200);
        }
        if ("table".equals(type)) {
            if (attrs.has("tableStyle") && !TABLE_STYLES.contains(attrs.path("tableStyle").asText())) {
                throw new RichDocumentValidationException("table.tableStyle is invalid");
            }
            validateShortText(attrs, "caption", 200);
        }
        if ("tableCell".equals(type) || "tableHeader".equals(type)) {
            for (String attribute : List.of("colspan", "rowspan")) {
                int span = integerAttribute(attrs, attribute, 1);
                if (span < 1 || span > 50) {
                    throw new RichDocumentValidationException(type + "." + attribute + " must be between 1 and 50");
                }
            }
            JsonNode colwidth = attrs.get("colwidth");
            if (colwidth != null && !colwidth.isNull()) {
                if (!colwidth.isArray() || colwidth.isEmpty() || colwidth.size() > 50) {
                    throw new RichDocumentValidationException(type + ".colwidth must be a non-empty array");
                }
                for (JsonNode width : colwidth) {
                    if (!width.isIntegralNumber() || width.asInt() < 1 || width.asInt() > 10_000) {
                        throw new RichDocumentValidationException(type + ".colwidth contains an invalid width");
                    }
                }
            }
            if (attrs.hasNonNull("align") && !TEXT_ALIGNMENTS.contains(attrs.path("align").asText())) {
                throw new RichDocumentValidationException(type + ".align is invalid");
            }
        }
    }

    private static void validateMarks(JsonNode marks) {
        if (marks == null || marks.isNull()) {
            return;
        }
        if (!marks.isArray()) {
            throw new RichDocumentValidationException("marks must be an array");
        }
        for (JsonNode mark : marks) {
            if (!mark.isObject() || mark.size() != 1 || !MARK_TYPES.contains(mark.path("type").asText())) {
                throw new RichDocumentValidationException("Unsupported text mark");
            }
        }
    }

    private static void validateParent(String type, String parentType) {
        if ("doc".equals(type) && parentType != null) {
            throw new RichDocumentValidationException("doc may only be the root node");
        }
        if ("tableRow".equals(type) && !"table".equals(parentType)) {
            throw new RichDocumentValidationException("tableRow must be inside table");
        }
        if (("tableCell".equals(type) || "tableHeader".equals(type)) && !"tableRow".equals(parentType)) {
            throw new RichDocumentValidationException(type + " must be inside tableRow");
        }
        if ("listItem".equals(type)
                && !("bulletList".equals(parentType) || "orderedList".equals(parentType))) {
            throw new RichDocumentValidationException("listItem must be inside bulletList or orderedList");
        }
        if (("bulletList".equals(parentType) || "orderedList".equals(parentType))
                && !"listItem".equals(type)) {
            throw new RichDocumentValidationException(parentType + " may only contain listItem nodes");
        }
        if (("bulletList".equals(type) || "orderedList".equals(type))
                && !("doc".equals(parentType) || "listItem".equals(parentType))) {
            throw new RichDocumentValidationException(type + " must be inside doc or listItem");
        }
        if (("text".equals(type) || "citation".equals(type) || "hardBreak".equals(type))
                && !("paragraph".equals(parentType) || "heading".equals(parentType))) {
            throw new RichDocumentValidationException(type + " must be inside paragraph or heading");
        }
    }

    private static int integerAttribute(JsonNode attrs, String name, int defaultValue) {
        if (attrs == null || !attrs.has(name)) {
            return defaultValue;
        }
        JsonNode value = attrs.path(name);
        if (!value.isIntegralNumber()) {
            return Integer.MIN_VALUE;
        }
        return value.asInt();
    }

    private static long longAttribute(JsonNode attrs, String name, long defaultValue) {
        if (attrs == null || !attrs.has(name)) {
            return defaultValue;
        }
        JsonNode value = attrs.path(name);
        if (!value.isIntegralNumber()) {
            return Long.MIN_VALUE;
        }
        return value.asLong();
    }

    private static void validateShortText(JsonNode attrs, String name, int maxLength) {
        if (!attrs.has(name)) {
            return;
        }
        JsonNode value = attrs.path(name);
        if (!value.isTextual() || value.asText().length() > maxLength) {
            throw new RichDocumentValidationException(name + " is invalid");
        }
    }

    private ObjectNode paragraph(String text) {
        ObjectNode paragraph = emptyParagraph();
        if (!text.isEmpty()) {
            ObjectNode textNode = objectMapper.createObjectNode();
            textNode.put("type", "text");
            textNode.put("text", text);
            ((ArrayNode) paragraph.path("content")).add(textNode);
        }
        return paragraph;
    }

    private ObjectNode emptyParagraph() {
        ObjectNode paragraph = objectMapper.createObjectNode();
        paragraph.put("type", "paragraph");
        paragraph.putArray("content");
        return paragraph;
    }

    private static Set<Long> collectIds(JsonNode root, String nodeType, String attribute) {
        Set<Long> result = new LinkedHashSet<>();
        collectIds(root, nodeType, attribute, result);
        return result;
    }

    private static void collectIds(JsonNode node, String nodeType, String attribute, Set<Long> result) {
        if (nodeType.equals(node.path("type").asText())) {
            result.add(node.path("attrs").path(attribute).asLong());
        }
        JsonNode children = node.get("content");
        if (children != null) {
            for (JsonNode child : children) {
                collectIds(child, nodeType, attribute, result);
            }
        }
    }

    private static void collectCitationOccurrences(JsonNode node,
                                                   String path,
                                                   List<CitationOccurrence> result) {
        if ("citation".equals(node.path("type").asText())) {
            result.add(new CitationOccurrence(node.path("attrs").path("referenceId").asLong(), path));
        }
        JsonNode children = node.get("content");
        if (children != null) {
            for (int index = 0; index < children.size(); index++) {
                String childPath = path.isEmpty()
                        ? "content[" + index + "]"
                        : path + ".content[" + index + "]";
                collectCitationOccurrences(children.get(index), childPath, result);
            }
        }
    }

    private static String nodeText(JsonNode node) {
        String type = node.path("type").asText();
        if ("text".equals(type)) {
            return node.path("text").asText();
        }
        if ("hardBreak".equals(type)) {
            return "\n";
        }
        if ("citation".equals(type)) {
            return "[" + node.path("attrs").path("referenceId").asLong() + "]";
        }
        if ("image".equals(type)) {
            return node.path("attrs").path("caption").asText("");
        }
        if ("tableRow".equals(type)) {
            List<String> cells = new ArrayList<>();
            for (JsonNode child : node.path("content")) {
                cells.add(nodeText(child));
            }
            return String.join("\t", cells);
        }
        if ("table".equals(type)) {
            List<String> rows = new ArrayList<>();
            String caption = node.path("attrs").path("caption").asText("");
            if (!caption.isBlank()) {
                rows.add(caption);
            }
            for (JsonNode child : node.path("content")) {
                rows.add(nodeText(child));
            }
            return String.join("\n", rows);
        }
        if ("bulletList".equals(type) || "orderedList".equals(type) || "listItem".equals(type)) {
            List<String> items = new ArrayList<>();
            for (JsonNode child : node.path("content")) {
                items.add(nodeText(child));
            }
            return String.join("\n", items);
        }
        StringBuilder result = new StringBuilder();
        JsonNode children = node.get("content");
        if (children != null) {
            for (JsonNode child : children) {
                result.append(nodeText(child));
            }
        }
        return result.toString();
    }

    public record CitationOccurrence(long referenceId, String anchorPosition) { }
}
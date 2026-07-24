package com.papergen.document;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;

@Component
public class TemplateFormatCodec {
    private static final Set<String> ROOT_FIELDS = Set.of(
            "page", "body", "headings", "header", "footer", "references",
            "fontFamily", "fontSize", "lineHeight", "firstLineIndent", "margin", "heading");
    private static final Set<String> PAGE_FIELDS = Set.of(
            "size", "margins", "headerDistanceMm", "footerDistanceMm", "differentFirstPage");
    private static final Set<String> MARGIN_FIELDS = Set.of("topMm", "bottomMm", "leftMm", "rightMm");
    private static final Set<String> LEGACY_MARGIN_FIELDS = Set.of("top", "bottom", "left", "right");
    private static final Set<String> PARAGRAPH_FIELDS = Set.of(
            "fontFamilyZh", "fontFamilyEn", "fontSizePt", "bold", "alignment", "lineSpacing",
            "firstLineIndentChars", "spaceBeforePt", "spaceAfterPt");
    private static final Set<String> LEGACY_HEADING_FIELDS = Set.of("fontFamily", "fontSize", "align", "bold");
    private static final Set<String> HEADER_FIELDS = Set.of(
            "enabled", "text", "fontFamilyZh", "fontFamilyEn", "fontSizePt", "alignment");
    private static final Set<String> FOOTER_FIELDS = Set.of(
            "enabled", "text", "fontFamilyZh", "fontFamilyEn", "fontSizePt", "alignment", "pageNumber");
    private static final Set<String> PAGE_NUMBER_FIELDS = Set.of("enabled", "format", "startAt", "alignment");
    private static final Set<String> REFERENCE_FIELDS = Set.of(
            "style", "fontFamilyZh", "fontFamilyEn", "fontSizePt", "lineSpacing", "hangingIndentChars");
    private static final Set<String> ALIGNMENTS = Set.of("left", "center", "right", "justify");
    private static final Set<String> PAGE_NUMBER_FORMATS = Set.of("decimal", "roman-lower", "roman-upper");
    private static final Set<String> REFERENCE_STYLES = Set.of(
            "GB/T 7714-2015", "西财本科毕业论文规范", "APA", "MLA");
    private static final Map<String, Double> CHINESE_FONT_SIZES = Map.ofEntries(
            Map.entry("初号", 42.0), Map.entry("小初", 36.0), Map.entry("一号", 26.0),
            Map.entry("小一", 24.0), Map.entry("二号", 22.0), Map.entry("小二", 18.0),
            Map.entry("三号", 16.0), Map.entry("小三", 15.0), Map.entry("四号", 14.0),
            Map.entry("小四", 12.0), Map.entry("五号", 10.5), Map.entry("小五", 9.0));

    private final ObjectMapper objectMapper;

    public TemplateFormatCodec(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public TemplateFormat decode(JsonNode input) {
        JsonNode root = input == null || input.isNull() ? objectMapper.createObjectNode() : input;
        requireObject(root, "format");
        rejectUnknown(root, ROOT_FIELDS, "format");
        TemplateFormat defaults = defaults();

        TemplateFormat.Page page = page(root, defaults.page());
        TemplateFormat.ParagraphStyle body = body(root, defaults.body());
        TemplateFormat.HeadingStyles headings = headings(root, defaults.headings());
        TemplateFormat.Header header = header(root.get("header"), defaults.header());
        TemplateFormat.Footer footer = footer(root.get("footer"), defaults.footer());
        TemplateFormat.ReferenceStyle references = references(root.get("references"), defaults.references());
        return new TemplateFormat(page, body, headings, header, footer, references);
    }

    public TemplateFormat decode(String json) {
        try {
            return decode(objectMapper.readTree(json));
        } catch (JsonProcessingException exception) {
            throw new TemplateValidationException("模板格式必须是合法 JSON", exception);
        }
    }

    public String encode(TemplateFormat format) {
        try {
            return objectMapper.writeValueAsString(format);
        } catch (JsonProcessingException exception) {
            throw new TemplateValidationException("模板格式无法序列化", exception);
        }
    }

    public JsonNode toJsonNode(TemplateFormat format) {
        return objectMapper.valueToTree(format);
    }

    public TemplateFormat defaults() {
        TemplateFormat.Margins margins = new TemplateFormat.Margins(25.4, 25.4, 31.7, 31.7);
        TemplateFormat.Page page = new TemplateFormat.Page("A4", margins, 15, 15, true);
        TemplateFormat.ParagraphStyle body = new TemplateFormat.ParagraphStyle(
                "宋体", "Times New Roman", 12, false, "justify", 1.5, 2, 0, 0);
        TemplateFormat.HeadingStyles headings = new TemplateFormat.HeadingStyles(
                new TemplateFormat.ParagraphStyle("黑体", "Times New Roman", 16, true,
                        "center", 1.5, 0, 12, 12),
                new TemplateFormat.ParagraphStyle("黑体", "Times New Roman", 14, true,
                        "left", 1.5, 0, 10, 8),
                new TemplateFormat.ParagraphStyle("黑体", "Times New Roman", 12, true,
                        "left", 1.5, 0, 8, 6));
        TemplateFormat.Header header = new TemplateFormat.Header(
                false, "", "宋体", "Times New Roman", 9, "center");
        TemplateFormat.PageNumber pageNumber = new TemplateFormat.PageNumber(true, "decimal", 1, "center");
        TemplateFormat.Footer footer = new TemplateFormat.Footer(
                true, "", "宋体", "Times New Roman", 9, "center", pageNumber);
        TemplateFormat.ReferenceStyle references = new TemplateFormat.ReferenceStyle(
                "GB/T 7714-2015", "宋体", "Times New Roman", 10.5, 1.5, 2);
        return new TemplateFormat(page, body, headings, header, footer, references);
    }

    private TemplateFormat.Page page(JsonNode root, TemplateFormat.Page defaults) {
        JsonNode node = root.get("page");
        if (node == null || node.isNull()) {
            return new TemplateFormat.Page(defaults.size(), legacyMargins(root.get("margin"), defaults.margins()),
                    defaults.headerDistanceMm(), defaults.footerDistanceMm(), defaults.differentFirstPage());
        }
        requireObject(node, "page");
        rejectUnknown(node, PAGE_FIELDS, "page");
        String size = text(node, "size", defaults.size(), 10);
        if (!"A4".equals(size)) throw new TemplateValidationException("page.size 仅支持 A4");
        TemplateFormat.Margins margins = margins(node.get("margins"), defaults.margins());
        double headerDistance = number(node, "headerDistanceMm", defaults.headerDistanceMm(), 5, 50);
        double footerDistance = number(node, "footerDistanceMm", defaults.footerDistanceMm(), 5, 50);
        boolean differentFirst = bool(node, "differentFirstPage", defaults.differentFirstPage());
        return new TemplateFormat.Page(size, margins, headerDistance, footerDistance, differentFirst);
    }

    private TemplateFormat.Margins margins(JsonNode node, TemplateFormat.Margins defaults) {
        if (node == null || node.isNull()) return defaults;
        requireObject(node, "page.margins");
        rejectUnknown(node, MARGIN_FIELDS, "page.margins");
        return new TemplateFormat.Margins(
                number(node, "topMm", defaults.topMm(), 1, 60),
                number(node, "bottomMm", defaults.bottomMm(), 1, 60),
                number(node, "leftMm", defaults.leftMm(), 1, 60),
                number(node, "rightMm", defaults.rightMm(), 1, 60));
    }

    private TemplateFormat.Margins legacyMargins(JsonNode node, TemplateFormat.Margins defaults) {
        if (node == null || node.isNull()) return defaults;
        requireObject(node, "margin");
        rejectUnknown(node, LEGACY_MARGIN_FIELDS, "margin");
        return new TemplateFormat.Margins(
                legacyLength(node, "top", defaults.topMm()), legacyLength(node, "bottom", defaults.bottomMm()),
                legacyLength(node, "left", defaults.leftMm()), legacyLength(node, "right", defaults.rightMm()));
    }

    private TemplateFormat.ParagraphStyle body(JsonNode root, TemplateFormat.ParagraphStyle defaults) {
        JsonNode node = root.get("body");
        if (node != null && !node.isNull()) {
            return paragraph(node, defaults, "body");
        }
        String zh = text(root, "fontFamily", defaults.fontFamilyZh(), 100);
        double size = legacyFontSize(root.get("fontSize"), defaults.fontSizePt());
        double lineSpacing = number(root, "lineHeight", defaults.lineSpacing(), 1, 3);
        double indent = legacyIndent(root.get("firstLineIndent"), defaults.firstLineIndentChars());
        return new TemplateFormat.ParagraphStyle(zh, defaults.fontFamilyEn(), size, defaults.bold(),
                defaults.alignment(), lineSpacing, indent, defaults.spaceBeforePt(), defaults.spaceAfterPt());
    }

    private TemplateFormat.HeadingStyles headings(JsonNode root, TemplateFormat.HeadingStyles defaults) {
        JsonNode canonical = root.get("headings");
        if (canonical != null && !canonical.isNull()) {
            requireObject(canonical, "headings");
            rejectUnknown(canonical, Set.of("h1", "h2", "h3"), "headings");
            return new TemplateFormat.HeadingStyles(
                    paragraph(canonical.get("h1"), defaults.h1(), "headings.h1"),
                    paragraph(canonical.get("h2"), defaults.h2(), "headings.h2"),
                    paragraph(canonical.get("h3"), defaults.h3(), "headings.h3"));
        }
        JsonNode legacy = root.get("heading");
        if (legacy == null || legacy.isNull()) return defaults;
        requireObject(legacy, "heading");
        rejectUnknown(legacy, Set.of("h1", "h2", "h3"), "heading");
        return new TemplateFormat.HeadingStyles(
                legacyHeading(legacy.get("h1"), defaults.h1(), "heading.h1"),
                legacyHeading(legacy.get("h2"), defaults.h2(), "heading.h2"),
                legacyHeading(legacy.get("h3"), defaults.h3(), "heading.h3"));
    }

    private TemplateFormat.ParagraphStyle paragraph(JsonNode node,
                                                    TemplateFormat.ParagraphStyle defaults,
                                                    String path) {
        if (node == null || node.isNull()) return defaults;
        requireObject(node, path);
        rejectUnknown(node, PARAGRAPH_FIELDS, path);
        String alignment = alignment(node, "alignment", defaults.alignment());
        return new TemplateFormat.ParagraphStyle(
                text(node, "fontFamilyZh", defaults.fontFamilyZh(), 100),
                text(node, "fontFamilyEn", defaults.fontFamilyEn(), 100),
                number(node, "fontSizePt", defaults.fontSizePt(), 6, 72),
                bool(node, "bold", defaults.bold()), alignment,
                number(node, "lineSpacing", defaults.lineSpacing(), 1, 3),
                number(node, "firstLineIndentChars", defaults.firstLineIndentChars(), 0, 20),
                number(node, "spaceBeforePt", defaults.spaceBeforePt(), 0, 72),
                number(node, "spaceAfterPt", defaults.spaceAfterPt(), 0, 72));
    }

    private TemplateFormat.ParagraphStyle legacyHeading(JsonNode node,
                                                         TemplateFormat.ParagraphStyle defaults,
                                                         String path) {
        if (node == null || node.isNull()) return defaults;
        requireObject(node, path);
        rejectUnknown(node, LEGACY_HEADING_FIELDS, path);
        String align = text(node, "align", defaults.alignment(), 20);
        requireAlignment(align, path + ".align");
        return new TemplateFormat.ParagraphStyle(
                text(node, "fontFamily", defaults.fontFamilyZh(), 100), defaults.fontFamilyEn(),
                legacyFontSize(node.get("fontSize"), defaults.fontSizePt()),
                bool(node, "bold", defaults.bold()), align, defaults.lineSpacing(),
                defaults.firstLineIndentChars(), defaults.spaceBeforePt(), defaults.spaceAfterPt());
    }

    private TemplateFormat.Header header(JsonNode node, TemplateFormat.Header defaults) {
        if (node == null || node.isNull()) return defaults;
        if (node.isTextual()) {
            String value = safeText(node.asText(), "header", 200);
            return new TemplateFormat.Header(!value.isBlank(), value, defaults.fontFamilyZh(),
                    defaults.fontFamilyEn(), defaults.fontSizePt(), defaults.alignment());
        }
        requireObject(node, "header");
        rejectUnknown(node, HEADER_FIELDS, "header");
        return new TemplateFormat.Header(bool(node, "enabled", defaults.enabled()),
                text(node, "text", defaults.text(), 200),
                text(node, "fontFamilyZh", defaults.fontFamilyZh(), 100),
                text(node, "fontFamilyEn", defaults.fontFamilyEn(), 100),
                number(node, "fontSizePt", defaults.fontSizePt(), 6, 36),
                alignment(node, "alignment", defaults.alignment()));
    }

    private TemplateFormat.Footer footer(JsonNode node, TemplateFormat.Footer defaults) {
        if (node == null || node.isNull()) return defaults;
        if (node.isTextual()) {
            String legacy = safeText(node.asText(), "footer", 200);
            String alignment = legacy.contains("居中") ? "center" : defaults.alignment();
            TemplateFormat.PageNumber number = new TemplateFormat.PageNumber(
                    legacy.contains("页码"), defaults.pageNumber().format(), defaults.pageNumber().startAt(), alignment);
            return new TemplateFormat.Footer(true, "", defaults.fontFamilyZh(), defaults.fontFamilyEn(),
                    defaults.fontSizePt(), alignment, number);
        }
        requireObject(node, "footer");
        rejectUnknown(node, FOOTER_FIELDS, "footer");
        return new TemplateFormat.Footer(bool(node, "enabled", defaults.enabled()),
                text(node, "text", defaults.text(), 200),
                text(node, "fontFamilyZh", defaults.fontFamilyZh(), 100),
                text(node, "fontFamilyEn", defaults.fontFamilyEn(), 100),
                number(node, "fontSizePt", defaults.fontSizePt(), 6, 36),
                alignment(node, "alignment", defaults.alignment()),
                pageNumber(node.get("pageNumber"), defaults.pageNumber()));
    }

    private TemplateFormat.PageNumber pageNumber(JsonNode node, TemplateFormat.PageNumber defaults) {
        if (node == null || node.isNull()) return defaults;
        requireObject(node, "footer.pageNumber");
        rejectUnknown(node, PAGE_NUMBER_FIELDS, "footer.pageNumber");
        String format = text(node, "format", defaults.format(), 30);
        if (!PAGE_NUMBER_FORMATS.contains(format)) {
            throw new TemplateValidationException("footer.pageNumber.format 不受支持");
        }
        int startAt = integer(node, "startAt", defaults.startAt(), 1, 10_000);
        return new TemplateFormat.PageNumber(bool(node, "enabled", defaults.enabled()), format, startAt,
                alignment(node, "alignment", defaults.alignment()));
    }

    private TemplateFormat.ReferenceStyle references(JsonNode node, TemplateFormat.ReferenceStyle defaults) {
        if (node == null || node.isNull()) return defaults;
        requireObject(node, "references");
        rejectUnknown(node, REFERENCE_FIELDS, "references");
        String style = text(node, "style", defaults.style(), 50);
        if (!REFERENCE_STYLES.contains(style)) throw new TemplateValidationException("references.style 不受支持");
        return new TemplateFormat.ReferenceStyle(style,
                text(node, "fontFamilyZh", defaults.fontFamilyZh(), 100),
                text(node, "fontFamilyEn", defaults.fontFamilyEn(), 100),
                number(node, "fontSizePt", defaults.fontSizePt(), 6, 36),
                number(node, "lineSpacing", defaults.lineSpacing(), 1, 3),
                number(node, "hangingIndentChars", defaults.hangingIndentChars(), 0, 10));
    }

    private static void requireObject(JsonNode node, String path) {
        if (node == null || !node.isObject()) throw new TemplateValidationException(path + " 必须是对象");
    }

    private static void rejectUnknown(JsonNode node, Set<String> allowed, String path) {
        Iterator<String> fields = node.fieldNames();
        while (fields.hasNext()) {
            String field = fields.next();
            if (!allowed.contains(field)) throw new TemplateValidationException(path + " 包含未知字段 " + field);
        }
    }

    private static String text(JsonNode node, String field, String defaults, int maxLength) {
        if (node == null || !node.has(field) || node.get(field).isNull()) return defaults;
        if (!node.get(field).isTextual()) throw new TemplateValidationException(field + " 必须是文本");
        return safeText(node.get(field).asText(), field, maxLength);
    }

    private static String safeText(String value, String field, int maxLength) {
        if (value.length() > maxLength || value.chars().anyMatch(ch -> ch < 32 && ch != '\t')) {
            throw new TemplateValidationException(field + " 文本无效");
        }
        return value;
    }

    private static double number(JsonNode node, String field, double defaults, double min, double max) {
        if (node == null || !node.has(field) || node.get(field).isNull()) return defaults;
        JsonNode value = node.get(field);
        if (!value.isNumber() || !Double.isFinite(value.asDouble()) || value.asDouble() < min || value.asDouble() > max) {
            throw new TemplateValidationException(field + " 必须在 " + min + " 到 " + max + " 之间");
        }
        return value.asDouble();
    }

    private static int integer(JsonNode node, String field, int defaults, int min, int max) {
        if (node == null || !node.has(field) || node.get(field).isNull()) return defaults;
        JsonNode value = node.get(field);
        if (!value.isIntegralNumber() || value.asInt() < min || value.asInt() > max) {
            throw new TemplateValidationException(field + " 超出允许范围");
        }
        return value.asInt();
    }

    private static boolean bool(JsonNode node, String field, boolean defaults) {
        if (node == null || !node.has(field) || node.get(field).isNull()) return defaults;
        if (!node.get(field).isBoolean()) throw new TemplateValidationException(field + " 必须是布尔值");
        return node.get(field).asBoolean();
    }

    private static String alignment(JsonNode node, String field, String defaults) {
        String value = text(node, field, defaults, 20);
        requireAlignment(value, field);
        return value;
    }

    private static void requireAlignment(String value, String field) {
        if (!ALIGNMENTS.contains(value)) throw new TemplateValidationException(field + " 对齐方式不受支持");
    }

    private static double legacyFontSize(JsonNode node, double defaults) {
        if (node == null || node.isNull()) return defaults;
        if (node.isNumber()) {
            double value = node.asDouble();
            if (value < 6 || value > 72) throw new TemplateValidationException("fontSize 超出允许范围");
            return value;
        }
        if (!node.isTextual() || !CHINESE_FONT_SIZES.containsKey(node.asText())) {
            throw new TemplateValidationException("fontSize 字号不受支持");
        }
        return CHINESE_FONT_SIZES.get(node.asText());
    }

    private static double legacyLength(JsonNode node, String field, double defaults) {
        if (!node.has(field) || node.get(field).isNull()) return defaults;
        JsonNode value = node.get(field);
        if (value.isNumber()) return requireRange(value.asDouble(), 1, 60, field);
        if (!value.isTextual()) throw new TemplateValidationException(field + " 页边距无效");
        String text = value.asText().trim().toLowerCase();
        try {
            if (text.endsWith("cm")) return requireRange(Double.parseDouble(text.substring(0, text.length() - 2)) * 10, 1, 60, field);
            if (text.endsWith("mm")) return requireRange(Double.parseDouble(text.substring(0, text.length() - 2)), 1, 60, field);
        } catch (NumberFormatException ignored) {
            // Report the normalized validation error below.
        }
        throw new TemplateValidationException(field + " 页边距无效");
    }

    private static double legacyIndent(JsonNode node, double defaults) {
        if (node == null || node.isNull()) return defaults;
        if (node.isNumber()) return requireRange(node.asDouble(), 0, 20, "firstLineIndent");
        if (node.isTextual() && node.asText().endsWith("em")) {
            try {
                return requireRange(Double.parseDouble(node.asText().replace("em", "")), 0, 20, "firstLineIndent");
            } catch (NumberFormatException ignored) {
                // Report below.
            }
        }
        throw new TemplateValidationException("firstLineIndent 无效");
    }

    private static double requireRange(double value, double min, double max, String field) {
        if (!Double.isFinite(value) || value < min || value > max) {
            throw new TemplateValidationException(field + " 超出允许范围");
        }
        return value;
    }
}
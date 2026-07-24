package com.papergen.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.PaperType;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFStyle;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STLineSpacingRule;

import java.io.ByteArrayInputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;

class FormalCourseExportAcceptanceTest {
    private static final String GENERATED_COVER_TITLE = "禁止显示的封面容器";
    private static final String GENERATED_SUMMARY_TITLE = "禁止显示的摘要容器";
    private static final String GENERATED_BODY_TITLE = "禁止显示的正文容器";
    private static final String GENERATED_REFERENCES_TITLE = "禁止显示的参考文献容器";

    @Test
    void generatesInspectableFormalCourseDocxPdfAndXhtmlArtifacts() throws Exception {
        Path output = Path.of("target", "acceptance");
        Files.createDirectories(output);
        Files.write(output.resolve("course-acceptance-figure.png"), Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="));
        PaperDocumentModel model = formalCourseModel();
        new CoursePaperComplianceValidator(new RichDocumentCodec(new ObjectMapper()))
                .validateDocument(model);

        String xhtml = new XhtmlPaperRenderer().render(model);
        byte[] docx = new DocxPaperRenderer(output.toString()).render(model);
        byte[] pdf = new PdfPaperRenderer(new XhtmlPaperRenderer(), output.toString(), "").render(model);
        Path xhtmlPath = output.resolve("swufe-course-paper.xhtml");
        Path docxPath = output.resolve("swufe-course-paper.docx");
        Path pdfPath = output.resolve("swufe-course-paper.pdf");
        Files.writeString(xhtmlPath, xhtml, StandardCharsets.UTF_8);
        Files.write(docxPath, docx);
        Files.write(pdfPath, pdf);

        assertThat(xhtmlPath).isRegularFile();
        assertThat(docxPath).isRegularFile();
        assertThat(pdfPath).isRegularFile();
        assertXhtml(xhtml);
        assertDocx(docx);
        assertPdf(pdf);
    }

    private static void assertXhtml(String xhtml) {
        assertThat(xhtml)
                .contains("<body class=\"course-paper\">", "在线论文规范化编辑与导出验收",
                        "《机器学习与数据分析》", "42411155", "李秉泽",
                        "计算机与人工智能学院", "2024级", "计算机科学与技术",
                        "2025-2026学年", "第2学期",
                        "<ul>", "<ol start=\"4\">", "paper-resource:41",
                        "表 1 模型性能", "#D9E2F3")
                .doesNotContain(GENERATED_COVER_TITLE, GENERATED_SUMMARY_TITLE,
                        GENERATED_BODY_TITLE, GENERATED_REFERENCES_TITLE,
                        ">参考文献<", "{{", " PAGE ");
        assertInOrder(xhtml,
                "报告摘要",
                "主要模型方法", "支持向量机、随机森林与梯度提升树",
                "模型的最佳性能", "测试集准确率 98.7%",
                "报告总字数", "8 240 字",
                "代码行数", "486 行",
                "报告正文",
                "学生自定一级标题",
                "学生自定二级标题",
                "学生自定三级标题");
        assertThat(xhtml).doesNotContain(
                "一、课程设计目的介绍",
                "二、选用的机器学习模型原理性介绍",
                "三、模型构建和数据分析过程",
                "四、课程设计总结");
    }

    private static void assertDocx(byte[] docx) throws Exception {
        assertThat(docx).startsWith(0x50, 0x4b);
        Map<String, byte[]> parts = unzip(docx);
        String packageXml = parts.entrySet().stream()
                .filter(entry -> entry.getKey().endsWith(".xml") || entry.getKey().endsWith(".rels"))
                .map(entry -> new String(entry.getValue(), StandardCharsets.UTF_8))
                .reduce("", (left, right) -> left + "\n" + right);
        assertThat(packageXml)
                .doesNotContain("<Pages>10</Pages>", "<Words>425</Words>",
                        "<Characters>467</Characters>", "<TotalTime>2</TotalTime>",
                        "WPS Office_12.1.0.26895_", "F1E327BC-269C-435d-A152-05C5408002CA",
                        "TargetMode=\"External\"", " PAGE ", "{{");
        assertThat(parts.keySet()).noneMatch(name ->
                name.startsWith("word/header") || name.startsWith("word/footer"));

        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(docx))) {
            var section = document.getDocument().getBody().getSectPr();
            assertThat(section.getPgSz().getW()).isEqualTo(BigInteger.valueOf(11906));
            assertThat(section.getPgSz().getH()).isEqualTo(BigInteger.valueOf(16838));
            assertThat(section.getPgMar().getTop()).isEqualTo(BigInteger.valueOf(1134));
            assertThat(section.getPgMar().getRight()).isEqualTo(BigInteger.valueOf(1797));
            assertThat(section.getPgMar().getBottom()).isEqualTo(BigInteger.valueOf(244));
            assertThat(section.getPgMar().getLeft()).isEqualTo(BigInteger.valueOf(1797));
            assertThat(section.getPgMar().getHeader()).isEqualTo(BigInteger.valueOf(851));
            assertThat(section.getPgMar().getFooter()).isEqualTo(BigInteger.valueOf(992));
            assertThat(section.xmlText()).doesNotContain("titlePg", "pgNumType");
            assertThat(document.getHeaderList()).isEmpty();
            assertThat(document.getFooterList()).isEmpty();

            String paragraphs = document.getParagraphs().stream()
                    .map(XWPFParagraph::getText)
                    .reduce("", (left, right) -> left + "\n" + right);
            assertThat(paragraphs)
                    .contains("在线论文规范化编辑与导出验收", "《机器学习与数据分析》",
                            "42411155", "李秉泽", "计算机与人工智能学院", "2024级",
                            "计算机科学与技术", "2025-2026学年", "第2学期",
                            "课程目标正文。", "嵌套第四步清洗数据", "图 1 模型性能",
                            "表 1 模型性能")
                    .doesNotContain(GENERATED_COVER_TITLE, GENERATED_SUMMARY_TITLE,
                            GENERATED_BODY_TITLE, GENERATED_REFERENCES_TITLE,
                            "参考文献", "{{", "《《", "》》");
            assertInOrder(paragraphs,
                    "报告摘要", "报告正文",
                    "学生自定一级标题",
                    "学生自定二级标题",
                    "学生自定三级标题");

            assertCourseStyle(document.getStyles().getStyle("PaperBody"),
                    24, false, 360, 80, 80, STLineSpacingRule.EXACT);
            assertCourseStyle(document.getStyles().getStyle("PaperHeading1"),
                    32, true, 480, 120, 120, STLineSpacingRule.EXACT);
            assertCourseStyle(document.getStyles().getStyle("PaperHeading2"),
                    28, true, 420, 200, 80, STLineSpacingRule.EXACT);
            assertThat(document.getStyles().getStyle("PaperCaption").getCTStyle()
                    .getRPr().getSzArray(0).getVal()).isEqualTo(BigInteger.valueOf(21));
            assertThat(document.getStyles().getStyle("PaperCaption").getCTStyle()
                    .getRPr().sizeOfIArray()).isEqualTo(1);

            assertThat(document.getAllPictures()).hasSizeGreaterThanOrEqualTo(2);
            assertThat(document.getTables()).hasSize(3);
            assertThat(document.getTables().get(1).getText())
                    .contains("主要模型方法", "测试集准确率 98.7%", "8 240 字", "486 行");
            var bodyTable = document.getTables().get(2);
            assertThat(bodyTable.getText())
                    .contains("指标", "数值", "准确率", "98.7%");
            assertThat(bodyTable.getCTTbl().xmlText())
                    .contains("D9E2F3")
                    .doesNotContain("w:val=\"single\"");
            assertThat(document.getParagraphs()).filteredOn(paragraph ->
                            Set.of("真实项目能力", "工程实践能力", "第一步采集数据",
                                            "嵌套第四步清洗数据")
                                    .contains(paragraph.getText()))
                    .hasSize(4)
                    .allSatisfy(paragraph -> assertThat(paragraph.getNumID()).isNotNull());
            assertThat(document.getParagraphs())
                    .filteredOn(paragraph -> "嵌套第四步清洗数据".equals(paragraph.getText()))
                    .singleElement()
                    .satisfies(paragraph -> assertThat(paragraph.getNumIlvl()).isEqualTo(BigInteger.ONE));

            var core = document.getProperties().getCoreProperties();
            assertThat(core.getCreator()).isNullOrEmpty();
            assertThat(core.getLastModifiedByUser()).isNullOrEmpty();
            assertThat(core.getTitle()).isNullOrEmpty();
            assertThat(core.getSubject()).isNullOrEmpty();
            assertThat(core.getDescription()).isNullOrEmpty();
            assertThat(core.getKeywords()).isNullOrEmpty();
        }
    }

    private static void assertPdf(byte[] pdf) throws Exception {
        assertThat(pdf).startsWith("%PDF".getBytes(StandardCharsets.US_ASCII));
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(document.getNumberOfPages()).isGreaterThanOrEqualTo(2);
            String text = new PDFTextStripper().getText(document);
            assertThat(text)
                    .contains("在线论文规范化编辑与导出验收", "机器学习与数据分析",
                            "李秉泽", "评语：", "得分：", "评阅教师签字：",
                            "报告摘要", "课程目标正文。",
                            "学生自定一级标题", "学生自定三级标题")
                    .doesNotContain(GENERATED_COVER_TITLE, GENERATED_SUMMARY_TITLE,
                            GENERATED_BODY_TITLE, GENERATED_REFERENCES_TITLE, "参考文献");
            assertInOrder(text,
                    "报告摘要", "报告正文",
                    "学生自定一级标题",
                    "学生自定二级标题",
                    "学生自定三级标题");
            for (int pageNumber = 1; pageNumber <= document.getNumberOfPages(); pageNumber++) {
                PDFTextStripper pageStripper = new PDFTextStripper();
                pageStripper.setStartPage(pageNumber);
                pageStripper.setEndPage(pageNumber);
                assertThat(pageStripper.getText(document))
                        .as("formal course acceptance PDF page %s must not be blank", pageNumber)
                        .isNotBlank();
            }
            int imageCount = 0;
            for (PDPage page : document.getPages()) {
                for (COSName name : page.getResources().getXObjectNames()) {
                    PDXObject object = page.getResources().getXObject(name);
                    if (object instanceof PDImageXObject) imageCount++;
                }
            }
            assertThat(imageCount).isGreaterThanOrEqualTo(2);
        }
    }

    private static PaperDocumentModel formalCourseModel() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        JsonNode empty = mapper.readTree("{\"type\":\"doc\",\"content\":[]}");
        JsonNode reportBody = mapper.readTree("""
                {"type":"doc","content":[
                  {"type":"heading","attrs":{"level":1},"content":[{"type":"text","text":"学生自定一级标题"}]},
                  {"type":"paragraph","content":[{"type":"text","text":"课程目标正文。"}]},
                  {"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"学生自定二级标题"}]},
                  {"type":"heading","attrs":{"level":3},"content":[{"type":"text","text":"学生自定三级标题"}]},
                  {"type":"bulletList","content":[
                    {"type":"listItem","content":[
                      {"type":"paragraph","content":[{"type":"text","text":"真实项目能力"}]},
                      {"type":"orderedList","attrs":{"start":4},"content":[
                        {"type":"listItem","content":[
                          {"type":"paragraph","content":[{"type":"text","text":"嵌套第四步清洗数据"}]}
                        ]}
                      ]}
                    ]},
                    {"type":"listItem","content":[
                      {"type":"paragraph","content":[{"type":"text","text":"工程实践能力"}]}
                    ]}
                  ]},
                  {"type":"orderedList","attrs":{"start":1},"content":[
                    {"type":"listItem","content":[
                      {"type":"paragraph","content":[{"type":"text","text":"第一步采集数据"}]}
                    ]}
                  ]},
                  {"type":"image","attrs":{"resourceId":41,"caption":"图 1 模型性能","alignment":"center","widthPercent":60}},
                  {"type":"table","attrs":{"tableStyle":"grid","caption":"表 1 模型性能"},"content":[
                    {"type":"tableRow","content":[
                      {"type":"tableHeader","content":[{"type":"paragraph","content":[{"type":"text","text":"指标"}]}]},
                      {"type":"tableHeader","content":[{"type":"paragraph","content":[{"type":"text","text":"数值"}]}]}
                    ]},
                    {"type":"tableRow","content":[
                      {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"准确率"}]}]},
                      {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"98.7%"}]}]}
                    ]}
                  ]}
                ]}
                """);
        List<PaperDocumentModel.ChapterItem> chapters = List.of(
                chapter(90L, null, 1, 90, GENERATED_REFERENCES_TITLE, "references", empty, false),
                chapter(1L, null, 1, 1, GENERATED_COVER_TITLE, "cover", empty, false),
                chapter(13L, 10L, 2, 13, "旧摘要字数标题", "summary_word_count",
                        text(mapper, "8 240 字"), true),
                chapter(20L, null, 1, 20, GENERATED_BODY_TITLE, "body", empty, false),
                chapter(10L, null, 1, 10, GENERATED_SUMMARY_TITLE, "report_summary", empty, false),
                chapter(14L, 10L, 2, 14, "旧摘要代码标题", "summary_code_lines",
                        text(mapper, "486 行"), true),
                chapter(21L, 20L, 2, 21, "报告正文（标题与内容由学生自行确定）",
                        "report_body", reportBody, true),
                chapter(11L, 10L, 2, 11, "旧摘要方法标题", "summary_methods",
                        text(mapper, "支持向量机、随机森林与梯度提升树"), true),
                chapter(12L, 10L, 2, 12, "旧摘要性能标题", "summary_best_performance",
                        text(mapper, "测试集准确率 98.7%"), true));
        return new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(
                        42411155L, "在线论文规范化编辑与导出验收", PaperType.course, PaperStatus.draft,
                        "李秉泽", "计算机与人工智能学院", "",
                        "", "计算机科学与技术", "42411155", "2024级",
                        "COURSE_REPORT", null, null, "机器学习与数据分析",
                        "2025-2026学年", "第2学期"),
                new PaperDocumentModel.TemplateInfo(
                        3L, 7L, CoursePaperComplianceValidator.FORMAL_TEMPLATE_VERSION,
                        mapper.readTree("[]")),
                formalCourseFormat(),
                chapters,
                List.of(new PaperDocumentModel.ResourceItem(
                        41L, 21L, "image/png", "course-acceptance-figure.png",
                        "course-acceptance-figure.png", "图 1 模型性能")),
                List.of(),
                Map.of());
    }

    private static TemplateFormat formalCourseFormat() {
        var body = new TemplateFormat.ParagraphStyle(
                "宋体", "Times New Roman", 12, false, "justify", 1.5, 0, 4, 4);
        var headings = new TemplateFormat.HeadingStyles(
                new TemplateFormat.ParagraphStyle(
                        "宋体", "Times New Roman", 16, true, "left", 1.5, 0, 6, 6),
                new TemplateFormat.ParagraphStyle(
                        "宋体", "Times New Roman", 14, true, "left", 1.5, 0, 10, 4),
                new TemplateFormat.ParagraphStyle(
                        "宋体", "Times New Roman", 12, true, "left", 1, 0, 0, 0));
        return new TemplateFormat(
                new TemplateFormat.Page(
                        "A4", new TemplateFormat.Margins(20, 4.3, 31.7, 31.7), 15, 15, false),
                body,
                headings,
                new TemplateFormat.Header(false, "", "宋体", "Times New Roman", 9, "center"),
                new TemplateFormat.Footer(
                        false, "", "宋体", "Times New Roman", 9, "center",
                        new TemplateFormat.PageNumber(false, "decimal", 1, "center")),
                new TemplateFormat.ReferenceStyle(
                        "GB/T 7714-2015", "宋体", "Times New Roman", 10.5, 1.5, 2));
    }

    private static PaperDocumentModel.ChapterItem chapter(
            Long id, Long parentId, int level, int order, String title, String sectionKey,
            JsonNode content, boolean editable) {
        return new PaperDocumentModel.ChapterItem(
                id, parentId, level, order, title, sectionKey, content, true, editable);
    }

    private static JsonNode text(ObjectMapper mapper, String value) throws Exception {
        return mapper.readTree("""
                {"type":"doc","content":[
                  {"type":"paragraph","content":[{"type":"text","text":%s}]}
                ]}
                """.formatted(mapper.writeValueAsString(value)));
    }

    private static void assertCourseStyle(
            XWPFStyle style, int halfPoints, boolean bold, int line, int before, int after,
            STLineSpacingRule.Enum lineRule) {
        assertThat(style).isNotNull();
        var ctStyle = style.getCTStyle();
        assertThat(ctStyle.getRPr().getRFontsArray(0).getEastAsia()).isEqualTo("宋体");
        assertThat(ctStyle.getRPr().getSzArray(0).getVal()).isEqualTo(BigInteger.valueOf(halfPoints));
        assertThat(ctStyle.getRPr().sizeOfBArray() > 0).isEqualTo(bold);
        assertThat(ctStyle.getPPr().getSpacing().getLine()).isEqualTo(BigInteger.valueOf(line));
        assertThat(ctStyle.getPPr().getSpacing().getBefore()).isEqualTo(BigInteger.valueOf(before));
        assertThat(ctStyle.getPPr().getSpacing().getAfter()).isEqualTo(BigInteger.valueOf(after));
        assertThat(ctStyle.getPPr().getSpacing().getLineRule()).isEqualTo(lineRule);
    }

    private static Map<String, byte[]> unzip(byte[] bytes) throws Exception {
        Map<String, byte[]> parts = new LinkedHashMap<>();
        try (ZipInputStream input = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = input.getNextEntry()) != null) {
                if (!entry.isDirectory()) parts.put(entry.getName(), input.readAllBytes());
            }
        }
        return parts;
    }

    private static void assertInOrder(String text, String... values) {
        int previous = -1;
        for (String value : values) {
            int current = text.indexOf(value, previous + 1);
            assertThat(current).as("position of %s", value).isGreaterThan(previous);
            previous = current;
        }
    }
}

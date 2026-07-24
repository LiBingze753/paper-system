package com.papergen.document;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.PaperType;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFStyle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STLineSpacingRule;

import java.io.ByteArrayInputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DocxPaperRendererTest {
    private static final Pattern DRAWING_ID =
            Pattern.compile("wp:docPr\\b[^>]*\\bid=\"([0-9]+)\"");

    @TempDir
    Path storageDir;

    @Test
    void rendersTemplateLayoutRichNodesImagesTablesCitationsAndReferences() throws Exception {
        Files.write(storageDir.resolve("figure.png"), Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="));
        ObjectMapper mapper = new ObjectMapper();
        TemplateFormat defaults = new TemplateFormatCodec(mapper).defaults();
        TemplateFormat format = new TemplateFormat(
                new TemplateFormat.Page("A4", new TemplateFormat.Margins(20, 22, 28, 24), 12, 13, true),
                new TemplateFormat.ParagraphStyle("宋体", "Times New Roman", 11, false,
                        "justify", 1.75, 2, 1, 3),
                defaults.headings(),
                new TemplateFormat.Header(true, "课程论文页眉", "宋体", "Times New Roman", 9, "center"),
                new TemplateFormat.Footer(true, "学校论文系统", "宋体", "Times New Roman", 9,
                        "center", new TemplateFormat.PageNumber(true, "roman-lower", 3, "center")),
                defaults.references());
        PaperDocumentModel model = new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(1L, "结构化论文", PaperType.course, PaperStatus.draft,
                        "张同学", "计算机学院", "王老师"),
                new PaperDocumentModel.TemplateInfo(3L, 7L, "1.0.0", mapper.readTree("[]")),
                format,
                List.of(new PaperDocumentModel.ChapterItem(2L, null, 1, 0, "第一章 绪论",
                        mapper.readTree("""
                                {"type":"doc","content":[
                                  {"type":"paragraph","attrs":{"textAlign":"center","firstLineIndent":2},"content":[
                                    {"type":"text","text":"加粗正文","marks":[{"type":"bold"}]},
                                    {"type":"text","text":"引用"},
                                    {"type":"citation","attrs":{"referenceId":9}}
                                  ]},
                                  {"type":"image","attrs":{"resourceId":4,"caption":"图 1 示例","alignment":"center","widthPercent":60}},
                                  {"type":"table","attrs":{"tableStyle":"three-line","caption":"表 1 数据"},"content":[
                                    {"type":"tableRow","content":[
                                      {"type":"tableHeader","attrs":{"colspan":1,"rowspan":1},"content":[{"type":"paragraph","content":[{"type":"text","text":"指标"}]}]},
                                      {"type":"tableHeader","attrs":{"colspan":1,"rowspan":1},"content":[{"type":"paragraph","content":[{"type":"text","text":"数值"}]}]}
                                    ]},
                                    {"type":"tableRow","content":[
                                      {"type":"tableCell","attrs":{"colspan":1,"rowspan":1},"content":[{"type":"paragraph","content":[{"type":"text","text":"准确率"}]}]},
                                      {"type":"tableCell","attrs":{"colspan":1,"rowspan":1},"content":[{"type":"paragraph","content":[{"type":"text","text":"98%"}]}]}
                                    ]}
                                  ]}
                                ]}
                                """), true, true)),
                List.of(new PaperDocumentModel.ResourceItem(4L, 2L, "image/png", "figure.png",
                        "figure.png", "图 1 示例")),
                List.of(new PaperDocumentModel.ReferenceItem(9L, "作者", "文献题名", "期刊", 2026,
                        "1", "2", "3-4", null, 1)),
                Map.of(9L, 1));

        byte[] bytes = new DocxPaperRenderer(storageDir.toString()).render(model);

        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            var section = document.getDocument().getBody().getSectPr();
            assertEquals(BigInteger.valueOf(11906), section.getPgSz().getW());
            assertEquals(BigInteger.valueOf(16838), section.getPgSz().getH());
            assertEquals(BigInteger.valueOf(1587), section.getPgMar().getLeft());
            assertEquals(BigInteger.valueOf(1361), section.getPgMar().getRight());
            assertEquals(BigInteger.valueOf(1134), section.getPgMar().getTop());
            assertEquals(BigInteger.valueOf(1247), section.getPgMar().getBottom());
            assertThat(section.xmlText()).contains("titlePg", "pgNumType").contains("start=\"3\"", "fmt=\"lowerRoman\"");

            assertThat(document.getHeaderList()).singleElement().satisfies(header ->
                    assertThat(header.getText()).contains("课程论文页眉"));
            assertThat(document.getFooterList()).singleElement().satisfies(footer -> {
                assertThat(footer.getText()).contains("学校论文系统");
                assertThat(footer._getHdrFtr().xmlText()).contains("PAGE");
            });

            String paragraphs = document.getParagraphs().stream()
                    .map(paragraph -> paragraph.getText()).reduce("", (left, right) -> left + "\n" + right);
            assertThat(paragraphs).contains("结构化论文", "第一章 绪论", "加粗正文引用[1]", "参考文献", "[1] 作者. 文献题名");
            assertThat(document.getParagraphs()).filteredOn(paragraph -> paragraph.getText().contains("加粗正文"))
                    .singleElement().satisfies(paragraph -> {
                        assertEquals(ParagraphAlignment.CENTER, paragraph.getAlignment());
                        assertThat(paragraph.getRuns().get(0).isBold()).isTrue();
                    });
            assertThat(document.getAllPictures()).hasSize(1);
            assertThat(document.getTables()).hasSize(1);
            assertThat(document.getTables().get(0).getText()).contains("指标", "数值", "准确率", "98%");
            assertThat(document.getTables().get(0).getCTTbl().xmlText())
                    .contains("tblBorders", "top", "bottom", "insideH");
        }
    }

    @Test
    void rendersFormalGraduationCoverDeclarationTocAndBackCover() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        TemplateFormat defaults = new TemplateFormatCodec(mapper).defaults();
        TemplateFormat format = new TemplateFormat(
                new TemplateFormat.Page("A4", new TemplateFormat.Margins(30, 30, 30, 30), 15, 15, true),
                defaults.body(), defaults.headings(), defaults.header(), defaults.footer(), defaults.references());
        var empty = mapper.readTree("{\"type\":\"doc\",\"content\":[]}");
        var text = mapper.readTree("{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"正文内容\"}]}]}");
        PaperDocumentModel model = new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(1L, "规范论文", PaperType.graduation, PaperStatus.draft,
                        "张同学", "计算机学院", "王老师", "Formal Thesis", "计算机科学", "42310001",
                        "2023级", "THESIS", 2026, 7),
                new PaperDocumentModel.TemplateInfo(1L, 1L, "2.0.0", mapper.readTree("[]")), format,
                List.of(
                        new PaperDocumentModel.ChapterItem(1L, null, 1, 0, "封面", "cover", empty, true, false),
                        new PaperDocumentModel.ChapterItem(2L, null, 1, 1, "摘要", "abstract_zh", text, true, true),
                        new PaperDocumentModel.ChapterItem(3L, null, 1, 2, "关键词", "keywords_zh", text, true, true),
                        new PaperDocumentModel.ChapterItem(4L, null, 1, 3, "正文", "body", empty, true, false),
                        new PaperDocumentModel.ChapterItem(5L, 4L, 2, 4, "1 绪论", "chapter_1", text, true, true),
                        new PaperDocumentModel.ChapterItem(6L, null, 1, 5, "致谢", "acknowledgements", text, true, true)),
                List.of(), List.of(), Map.of());

        byte[] bytes = new DocxPaperRenderer(storageDir.toString()).render(model);

        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            String paragraphs = document.getParagraphs().stream().map(p -> p.getText())
                    .reduce("", (left, right) -> left + "\n" + right);
            assertThat(paragraphs).contains("本科毕业论文", "论文题目：", "规范论文", "本科毕业论文原创性及知识产权声明",
                    "摘要", "目录", "1 绪论", "致谢");
            assertThat(document.getDocument().xmlText()).contains("TOC");
            assertThat(document.getSettings().getCTSettings().xmlText()).contains("updateFields", "mirrorMargins");
            assertThat(document.getAllPictures()).hasSize(2);
            assertThat(document.getFooterList()).hasSize(3).allSatisfy(footer ->
                    assertThat(footer._getHdrFtr().xmlText()).contains("PAGE"));
            assertThat(document.getParagraphs().stream()
                    .filter(paragraph -> paragraph.getCTP().isSetPPr()
                            && paragraph.getCTP().getPPr().isSetSectPr()).count()).isEqualTo(4);
            var section = document.getDocument().getBody().getSectPr();
            assertThat(section.getPgMar().getTop()).isEqualTo(BigInteger.valueOf(1701));
            assertThat(section.getPgMar().getLeft()).isEqualTo(BigInteger.valueOf(1701));
        }
    }

    @Test
    void rendersFormalCourseFromSanitizedShellWithExactSemanticOrderStylesAndRealLists() throws Exception {
        Files.write(storageDir.resolve("course-figure.png"), Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="));
        ObjectMapper mapper = new ObjectMapper();
        TemplateFormat defaults = new TemplateFormatCodec(mapper).defaults();
        var empty = mapper.readTree("{\"type\":\"doc\",\"content\":[]}");
        var summaryMethods = richText(mapper, "支持向量机与随机森林");
        var summaryPerformance = richText(mapper, "准确率 98.6%");
        var summaryWords = richText(mapper, "8 240");
        var summaryCode = richText(mapper, "486");
        var reportBody = mapper.readTree("""
                {"type":"doc","content":[
                  {"type":"heading","attrs":{"level":1},"content":[{"type":"text","text":"学生自定一级标题"}]},
                  {"type":"paragraph","content":[{"type":"text","text":"课程目的正文。"}]},
                  {"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"学生自定二级标题"}]},
                  {"type":"heading","attrs":{"level":3},"content":[{"type":"text","text":"学生自定三级标题"}]},
                  {"type":"bulletList","content":[
                    {"type":"listItem","content":[
                      {"type":"paragraph","content":[{"type":"text","text":"真实项目能力"}]},
                      {"type":"orderedList","attrs":{"start":7},"content":[
                        {"type":"listItem","content":[
                          {"type":"paragraph","content":[{"type":"text","text":"混合嵌套第七步验证模型"}]}
                        ]}
                      ]}
                    ]},
                    {"type":"listItem","content":[
                      {"type":"paragraph","content":[{"type":"text","text":"工程实践能力"}]}
                    ]}
                  ]},
                  {"type":"orderedList","attrs":{"start":1},"content":[
                    {"type":"listItem","content":[
                      {"type":"paragraph","content":[{"type":"text","text":"第一步采集数据"}]},
                      {"type":"orderedList","attrs":{"start":4},"content":[
                        {"type":"listItem","content":[
                          {"type":"paragraph","content":[{"type":"text","text":"嵌套第四步清洗数据"}]}
                        ]}
                      ]}
                    ]}
                  ]},
                  {"type":"image","attrs":{"resourceId":41,"caption":"图 1 模型性能","alignment":"center","widthPercent":60}},
                  {"type":"table","attrs":{"tableStyle":"three-line","caption":"表 1 指标"},"content":[
                    {"type":"tableRow","content":[
                      {"type":"tableHeader","content":[{"type":"paragraph","content":[{"type":"text","text":"指标"}]}]},
                      {"type":"tableHeader","content":[{"type":"paragraph","content":[{"type":"text","text":"数值"}]}]}
                    ]},
                    {"type":"tableRow","content":[
                      {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"准确率"}]}]},
                      {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"98.6%"}]}]}
                    ]}
                  ]}
                ]}
                """);
        PaperDocumentModel model = new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(
                        8L, "课程\r\n设计\t报告", PaperType.course, PaperStatus.draft,
                        "张\n同学", "计算机\t与人工智能学院", "",
                        "", "计算机\r\n科学与技术", "42410001\t", "2024级\r",
                        "THESIS", null, null, "《机器学习》", "2025 - 2026\r\n", "第2学期\t"),
                new PaperDocumentModel.TemplateInfo(3L, 7L,
                        CoursePaperComplianceValidator.FORMAL_TEMPLATE_VERSION, mapper.readTree("[]")),
                defaults,
                List.of(
                        chapter(90L, 0, "参考文献", "references", empty),
                        chapter(1L, 0, "封面", "cover", empty),
                        chapter(11L, 0, "报告摘要", "report_summary", empty),
                        chapter(15L, 0, "代码行数", "summary_code_lines", summaryCode),
                        chapter(13L, 0, "模型最佳性能", "summary_best_performance", summaryPerformance),
                        chapter(12L, 0, "主要模型方法", "summary_methods", summaryMethods),
                        chapter(14L, 0, "报告总字数", "summary_word_count", summaryWords),
                        chapter(10L, 0, "正文", "body", empty),
                        chapter(18L, 0, "报告正文（标题与内容由学生自行确定）",
                                "report_body", reportBody)),
                List.of(new PaperDocumentModel.ResourceItem(
                        41L, 18L, "image/png", "course-figure.png", "course-figure.png", "图 1 模型性能")),
                List.of(),
                Map.of());

        byte[] bytes = new DocxPaperRenderer(storageDir.toString()).render(model);
        Map<String, byte[]> parts = unzip(bytes);
        String documentXml = new String(parts.get("word/document.xml"), StandardCharsets.UTF_8);
        String packageXml = parts.entrySet().stream()
                .filter(entry -> entry.getKey().endsWith(".xml") || entry.getKey().endsWith(".rels"))
                .map(entry -> new String(entry.getValue(), StandardCharsets.UTF_8))
                .reduce("", (left, right) -> left + "\n" + right);
        assertThat(packageXml)
                .doesNotContain("<Pages>10</Pages>", "<Words>425</Words>",
                        "<Characters>467</Characters>", "<TotalTime>2</TotalTime>",
                        "WPS Office_12.1.0.26895_", "F1E327BC-269C-435d-A152-05C5408002CA");

        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            var section = document.getDocument().getBody().getSectPr();
            assertThat(section.getPgSz().getW()).isEqualTo(BigInteger.valueOf(11906));
            assertThat(section.getPgSz().getH()).isEqualTo(BigInteger.valueOf(16838));
            assertThat(section.getPgMar().getTop()).isEqualTo(BigInteger.valueOf(1134));
            assertThat(section.getPgMar().getRight()).isEqualTo(BigInteger.valueOf(1797));
            assertThat(section.getPgMar().getBottom()).isEqualTo(BigInteger.valueOf(244));
            assertThat(section.getPgMar().getLeft()).isEqualTo(BigInteger.valueOf(1797));
            assertThat(section.getPgMar().getHeader()).isEqualTo(BigInteger.valueOf(851));
            assertThat(section.getPgMar().getFooter()).isEqualTo(BigInteger.valueOf(992));
            assertThat(section.getDocGrid().getLinePitch()).isEqualTo(BigInteger.valueOf(312));
            assertThat(section.xmlText()).doesNotContain("titlePg", "pgNumType");
            assertThat(document.getSettings().getCTSettings().xmlText())
                    .doesNotContain("mirrorMargins");
            assertThat(document.getHeaderList()).isEmpty();
            assertThat(document.getFooterList()).isEmpty();

            String paragraphs = document.getParagraphs().stream()
                    .map(XWPFParagraph::getText).reduce("", (left, right) -> left + "\n" + right);
            assertThat(paragraphs)
                    .contains("课程 设计 报告", "《机器学习》", "42410001", "张 同学",
                            "计算机 与人工智能学院", "2024级", "计算机 科学与技术",
                            "2025 - 2026", "第2学期")
                    .doesNotContain("\r", "\t", "{{", "封面", "report_summary", "body", "references",
                            "《《", "》》");
            assertThat(count(paragraphs, "《机器学习》")).isEqualTo(1);
            assertInOrder(paragraphs,
                    "报告摘要",
                    "报告正文",
                    "学生自定一级标题",
                    "学生自定二级标题",
                    "学生自定三级标题");
            assertThat(paragraphs).doesNotContain(
                    "一、课程设计目的介绍",
                    "二、选用的机器学习模型原理性介绍",
                    "三、模型构建和数据分析过程",
                    "四、课程设计总结");
            assertThat(paragraphs).doesNotContain("参考文献");

            XWPFParagraph summary = document.getParagraphs().stream()
                    .filter(paragraph -> "报告摘要".equals(paragraph.getText()))
                    .findFirst().orElseThrow();
            assertThat(summary.isPageBreak()).isTrue();
            assertThat(summary.getAlignment()).isEqualTo(ParagraphAlignment.CENTER);
            assertThat(summary.getStyle()).isEqualTo("PaperReportLabel");
            assertThat(documentXml).doesNotContain("<w:br w:type=\"page\"");

            assertThat(document.getTables()).hasSize(3);
            assertThat(document.getTables().get(0).getText().replaceAll("\\s+", ""))
                    .contains("评语", "得分", "评阅教师签字");
            var summaryTable = document.getTables().get(1);
            assertThat(summaryTable.getNumberOfRows()).isEqualTo(4);
            assertThat(summaryTable.getRow(0).getTableCells()).hasSize(2);
            assertThat(summaryTable.getRow(0).getCell(0).getText()).isEqualTo("主要模型方法");
            assertThat(summaryTable.getRow(0).getCell(1).getText()).isEqualTo("支持向量机与随机森林");
            assertThat(summaryTable.getRow(1).getCell(0).getText()).isEqualTo("模型的最佳性能");
            assertThat(summaryTable.getRow(1).getCell(1).getText()).isEqualTo("准确率 98.6%");
            assertThat(summaryTable.getRow(2).getCell(0).getText()).isEqualTo("报告总字数");
            assertThat(summaryTable.getRow(2).getCell(1).getText()).isEqualTo("8 240");
            assertThat(summaryTable.getRow(3).getCell(0).getText()).isEqualTo("代码行数");
            assertThat(summaryTable.getRow(3).getCell(1).getText()).isEqualTo("486");
            assertThat(summaryTable.getCTTbl().xmlText())
                    .contains("tblBorders", "insideH", "insideV", "top", "bottom", "left", "right");

            assertCourseStyle(document.getStyles().getStyle("PaperBody"),
                    24, false, 360, 80, 80, STLineSpacingRule.EXACT, "both");
            assertCourseStyle(document.getStyles().getStyle("PaperHeading1"),
                    32, true, 480, 120, 120, STLineSpacingRule.EXACT, "left");
            assertCourseStyle(document.getStyles().getStyle("PaperHeading2"),
                    28, true, 420, 200, 80, STLineSpacingRule.EXACT, "left");
            assertCourseStyle(document.getStyles().getStyle("PaperHeading3"),
                    24, true, 240, 80, 40, STLineSpacingRule.AUTO, "left");
            assertCourseStyle(document.getStyles().getStyle("PaperCaption"),
                    21, false, 240, 40, 240, STLineSpacingRule.AUTO, "center");
            assertThat(document.getStyles().getStyle("PaperCaption").getCTStyle()
                    .getRPr().sizeOfIArray()).isEqualTo(1);
            assertThat(document.getStyles().getStyle("PaperReportLabel").getCTStyle()
                    .getRPr().sizeOfBArray()).isEqualTo(1);
            assertThat(document.getStyles().getStyle("PaperReportLabel").getCTStyle()
                    .getRPr().getSzArray(0).getVal()).isEqualTo(BigInteger.valueOf(32));
            assertThat(document.getStyles().getStyle("PaperTableText").getCTStyle()
                    .getRPr().getSzArray(0).getVal()).isEqualTo(BigInteger.valueOf(20));

            List<XWPFParagraph> listParagraphs = document.getParagraphs().stream()
                    .filter(paragraph -> Set.of(
                                    "真实项目能力", "混合嵌套第七步验证模型", "工程实践能力",
                                    "第一步采集数据", "嵌套第四步清洗数据")
                            .contains(paragraph.getText()))
                    .toList();
            assertThat(listParagraphs).hasSize(5);
            assertThat(listParagraphs).filteredOn(paragraph ->
                            !Set.of("嵌套第四步清洗数据", "混合嵌套第七步验证模型")
                                    .contains(paragraph.getText()))
                    .allSatisfy(paragraph -> {
                        assertThat(paragraph.getNumID()).isNotNull();
                        assertThat(paragraph.getIndentationLeft()).isEqualTo(850);
                        assertThat(paragraph.getIndentationHanging()).isEqualTo(360);
                        assertThat(paragraph.getSpacingBefore()).isEqualTo(40);
                        assertThat(paragraph.getSpacingAfter()).isEqualTo(40);
                    });
            assertThat(listParagraphs).filteredOn(paragraph -> "嵌套第四步清洗数据".equals(paragraph.getText()))
                    .singleElement().satisfies(paragraph -> {
                        assertThat(paragraph.getNumID()).isNotNull();
                        assertThat(paragraph.getNumIlvl()).isEqualTo(BigInteger.ONE);
                        assertThat(paragraph.getIndentationLeft()).isEqualTo(1210);
                    });
            assertThat(listParagraphs).filteredOn(paragraph -> "混合嵌套第七步验证模型".equals(paragraph.getText()))
                    .singleElement().satisfies(paragraph -> {
                        assertThat(paragraph.getNumID()).isNotNull();
                        assertThat(paragraph.getNumIlvl()).isEqualTo(BigInteger.ONE);
                        assertThat(paragraph.getIndentationLeft()).isEqualTo(1210);
                    });
            assertThat(parts).containsKey("word/numbering.xml");
            String numberingXml = new String(parts.get("word/numbering.xml"), StandardCharsets.UTF_8);
            assertThat(numberingXml)
                    .contains("w:numFmt w:val=\"bullet\"", "w:numFmt w:val=\"decimal\"")
                    .containsPattern("(?s)<w:lvl w:ilvl=\"1\">.*?<w:start w:val=\"4\".*?</w:lvl>")
                    .containsPattern("(?s)<w:lvl w:ilvl=\"1\">.*?<w:start w:val=\"7\".*?</w:lvl>");

            assertThat(document.getParagraphs()).filteredOn(paragraph -> "图 1 模型性能".equals(paragraph.getText()))
                    .singleElement().satisfies(caption -> {
                        assertThat(caption.getStyle()).isEqualTo("PaperCaption");
                        assertThat(caption.getAlignment()).isEqualTo(ParagraphAlignment.CENTER);
                        assertThat(caption.getSpacingBefore()).isEqualTo(40);
                        assertThat(caption.getSpacingAfter()).isEqualTo(240);
                    });
            assertThat(document.getParagraphs()).filteredOn(paragraph -> "表 1 指标".equals(paragraph.getText()))
                    .singleElement().satisfies(caption ->
                            assertThat(caption.getStyle()).isEqualTo("PaperCaption"));
            var bodyTable = document.getTables().get(2);
            assertThat(bodyTable.getCTTbl().xmlText())
                    .contains("D9E2F3")
                    .doesNotContain("w:val=\"single\"");
            bodyTable.getRows().forEach(row -> row.getTableCells().forEach(cell ->
                    cell.getParagraphs().forEach(paragraph ->
                            assertThat(paragraph.getStyle()).isEqualTo("PaperTableText"))));

            var core = document.getProperties().getCoreProperties();
            assertThat(core.getCreator()).isNullOrEmpty();
            assertThat(core.getLastModifiedByUser()).isNullOrEmpty();
            assertThat(core.getTitle()).isNullOrEmpty();
            assertThat(core.getSubject()).isNullOrEmpty();
            assertThat(core.getDescription()).isNullOrEmpty();
            assertThat(core.getKeywords()).isNullOrEmpty();
        }

        assertThat(packageXml).doesNotContain(" PAGE ", "TargetMode=\"External\"");
        assertThat(parts.keySet()).noneMatch(name ->
                name.startsWith("word/header") || name.startsWith("word/footer"));
        assertThat(documentXml).doesNotContain("{{");
        assertThat(count(documentXml, "<wp:anchor")).isEqualTo(5);
        assertThat(count(documentXml, "<wps:wsp")).isEqualTo(4);
        assertThat(count(documentXml, "<v:line")).isEqualTo(4);
        assertThat(count(documentXml, "<mc:AlternateContent")).isEqualTo(4);
        assertThat(sha256(parts.get("word/media/image1.jpeg")))
                .isEqualTo("880D16654C3714BE0124E6F454C8D4509080922E3E11C06D5E83CB6C5AB4A3B1");
        Matcher drawingIds = DRAWING_ID.matcher(documentXml);
        Set<String> uniqueIds = new HashSet<>();
        int drawingCount = 0;
        while (drawingIds.find()) {
            drawingCount++;
            uniqueIds.add(drawingIds.group(1));
        }
        assertThat(uniqueIds).hasSize(drawingCount);

        var invalidSummaryContent = mapper.readTree("""
                {"type":"doc","content":[
                  {"type":"paragraph","content":[
                    {"type":"text","text":"看似有效的摘要"},
                    {"type":"image","attrs":{"resourceId":41,"caption":"嵌套摘要图片","alignment":"center","widthPercent":80}}
                  ]}
                ]}
                """);
        List<PaperDocumentModel.ChapterItem> invalidSummaryChapters = model.chapters().stream()
                .map(chapter -> "summary_methods".equals(chapter.sectionKey())
                        ? chapter(12L, chapter.sortOrder(), chapter.title(), chapter.sectionKey(), invalidSummaryContent)
                        : chapter)
                .toList();
        PaperDocumentModel invalidSummary = new PaperDocumentModel(
                model.paper(), model.template(), model.format(), invalidSummaryChapters,
                model.resources(), model.references(), model.referenceNumbers());
        BizException summaryError = assertThrows(
                BizException.class,
                () -> new DocxPaperRenderer(storageDir.toString()).render(invalidSummary));
        assertEquals(422, summaryError.getCode());
        assertThat(summaryError.getMessage()).contains("摘要仅支持文本");
    }

    @Test
    void projectPaperDoesNotUseFormalCourseShellEvenWhenVersionMatches() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        TemplateFormat defaults = new TemplateFormatCodec(mapper).defaults();
        PaperDocumentModel model = new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(3L, "项目报告", PaperType.project, PaperStatus.draft,
                        "李同学", "统计学院", ""),
                new PaperDocumentModel.TemplateInfo(3L, 7L,
                        CoursePaperComplianceValidator.FORMAL_TEMPLATE_VERSION, mapper.readTree("[]")),
                defaults, List.of(), List.of(), List.of(), Map.of());

        byte[] bytes = new DocxPaperRenderer(storageDir.toString()).render(model);

        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            String paragraphs = document.getParagraphs().stream()
                    .map(XWPFParagraph::getText).reduce("", (left, right) -> left + "\n" + right);
            assertThat(paragraphs).contains("项目论文", "项目报告", "学院：统计学院", "学生：李同学")
                    .doesNotContain("报告摘要", "课程设计报告");
            assertThat(document.getDocument().xmlText()).doesNotContain("wp:anchor", "wps:wsp", "v:line");
        }
    }

    private static PaperDocumentModel.ChapterItem chapter(
            long id, int sortOrder, String title, String sectionKey, com.fasterxml.jackson.databind.JsonNode content) {
        return new PaperDocumentModel.ChapterItem(id, null, 1, sortOrder, title, sectionKey, content, true, true);
    }

    private static com.fasterxml.jackson.databind.JsonNode richText(ObjectMapper mapper, String text) throws Exception {
        var document = mapper.createObjectNode();
        document.put("type", "doc");
        var content = document.putArray("content");
        var paragraph = content.addObject();
        paragraph.put("type", "paragraph");
        var inline = paragraph.putArray("content").addObject();
        inline.put("type", "text");
        inline.put("text", text);
        return document;
    }

    private static void assertCourseStyle(
            XWPFStyle style,
            int halfPoints,
            boolean bold,
            int line,
            int before,
            int after,
            STLineSpacingRule.Enum lineRule,
            String alignment) {
        assertThat(style).isNotNull();
        var ctStyle = style.getCTStyle();
        assertThat(ctStyle.getRPr().getRFontsArray(0).getEastAsia()).isEqualTo("宋体");
        assertThat(ctStyle.getRPr().getSzArray(0).getVal()).isEqualTo(BigInteger.valueOf(halfPoints));
        assertThat(ctStyle.getRPr().sizeOfBArray() > 0).isEqualTo(bold);
        assertThat(ctStyle.getPPr().getSpacing().getLine()).isEqualTo(BigInteger.valueOf(line));
        assertThat(ctStyle.getPPr().getSpacing().getBefore()).isEqualTo(BigInteger.valueOf(before));
        assertThat(ctStyle.getPPr().getSpacing().getAfter()).isEqualTo(BigInteger.valueOf(after));
        assertThat(ctStyle.getPPr().getSpacing().getLineRule()).isEqualTo(lineRule);
        assertThat(ctStyle.getPPr().getJc().getVal().toString()).isEqualTo(alignment);
    }

    private static void assertInOrder(String text, String... values) {
        int previous = -1;
        for (String value : values) {
            int current = text.indexOf(value);
            assertThat(current).as(value).isGreaterThan(previous);
            previous = current;
        }
    }

    private static Map<String, byte[]> unzip(byte[] bytes) throws Exception {
        Map<String, byte[]> parts = new LinkedHashMap<>();
        try (ZipInputStream input = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = input.getNextEntry()) != null) {
                if (!entry.isDirectory()) {
                    parts.put(entry.getName(), input.readAllBytes());
                }
            }
        }
        return parts;
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().withUpperCase().formatHex(
                MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static int count(String value, String needle) {
        int result = 0;
        for (int index = value.indexOf(needle); index >= 0; index = value.indexOf(needle, index + needle.length())) {
            result++;
        }
        return result;
    }
}

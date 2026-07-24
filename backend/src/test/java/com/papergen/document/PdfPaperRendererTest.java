package com.papergen.document;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.PaperType;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PdfPaperRendererTest {
    @TempDir
    Path storageDir;

    @Test
    void rendersRealPaginatedPdfWithTextTableImageAndReferences() throws Exception {
        Files.write(storageDir.resolve("figure.png"), Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="));
        PaperDocumentModel model = model();

        byte[] pdf = new PdfPaperRenderer(new XhtmlPaperRenderer(), storageDir.toString(), "").render(model);

        assertThat(pdf).startsWith(new byte[]{'%', 'P', 'D', 'F'});
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(document.getNumberOfPages()).isGreaterThanOrEqualTo(2);
            String text = new PDFTextStripper().getText(document);
            assertThat(text).contains("Structured Paper", "Body content", "中文正文", "Metric", "98%", "[1]", "Author. Reference");
            assertThat(text).doesNotContain("####");
            boolean hasImage = false;
            for (var page : document.getPages()) {
                for (var name : page.getResources().getXObjectNames()) {
                    PDXObject object = page.getResources().getXObject(name);
                    hasImage |= object instanceof PDImageXObject;
                }
            }
            assertThat(hasImage).isTrue();
        }
    }

    @Test
    void rejectsConfiguredFontThatDoesNotExist() {
        PdfPaperRenderer renderer = new PdfPaperRenderer(new XhtmlPaperRenderer(), storageDir.toString(),
                storageDir.resolve("missing-font.ttf").toString());

        BizException error = assertThrows(BizException.class, () -> renderer.render(model()));

        assertEquals(500, error.getCode());
        assertThat(error.getMessage()).contains("字体");
    }

    @Test
    void rendersFormalCourseChineseCoverAndBodyWithoutGlobalFontOverride() throws Exception {
        byte[] pdf = new PdfPaperRenderer(new XhtmlPaperRenderer(), storageDir.toString(), "")
                .render(formalCourseModel());

        assertThat(pdf).startsWith(new byte[]{'%', 'P', 'D', 'F'});
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(document.getNumberOfPages()).isGreaterThanOrEqualTo(2);
            String text = new PDFTextStripper().getText(document);
            assertThat(text).contains(
                    "西南财经大学",
                    "课程设计报告",
                    "课程设计标题唯一值",
                    "张同学",
                    "得分：",
                    "评阅教师签字：",
                    "报告摘要",
                    "主要模型方法",
                    "支持向量机",
                    "报告正文",
                    "学生自定一级标题",
                    "课程目的中文正文",
                    "学生自定三级标题");
            assertThat(text).doesNotContain(
                    "参考文献", "禁止显示",
                    "一、课程设计目的介绍",
                    "二、选用的机器学习模型原理性介绍",
                    "三、模型构建和数据分析过程",
                    "四、课程设计总结");
            for (int pageNumber = 1; pageNumber <= document.getNumberOfPages(); pageNumber++) {
                PDFTextStripper pageStripper = new PDFTextStripper();
                pageStripper.setStartPage(pageNumber);
                pageStripper.setEndPage(pageNumber);
                assertThat(pageStripper.getText(document))
                        .as("formal course PDF page %s must not be blank", pageNumber)
                        .isNotBlank();
            }

            boolean hasImage = false;
            Set<String> fontNames = new HashSet<>();
            for (var page : document.getPages()) {
                for (var name : page.getResources().getXObjectNames()) {
                    PDXObject object = page.getResources().getXObject(name);
                    hasImage |= object instanceof PDImageXObject;
                }
                for (var name : page.getResources().getFontNames()) {
                    fontNames.add(page.getResources().getFont(name).getName());
                }
            }
            assertThat(hasImage).isTrue();
            if (Files.isRegularFile(Path.of("C:/Windows/Fonts/STXINWEI.TTF"))) {
                assertThat(fontNames)
                        .as("special cover font must survive PDF rendering instead of a global !important override")
                        .anyMatch(name -> name.toUpperCase().contains("STXINWEI"));
            }
            if (Files.isRegularFile(Path.of("C:/Windows/Fonts/STSONG.TTF"))) {
                assertThat(fontNames)
                        .as("course body font must be registered conditionally")
                        .anyMatch(name -> name.toUpperCase().contains("STSONG"));
            }
        }
    }

    @Test
    void preparesPdfXhtmlWithoutGlobalImportantOverride() throws Exception {
        PdfPaperRenderer renderer = new PdfPaperRenderer(
                new XhtmlPaperRenderer(), storageDir.toString(), "");
        String prepared = renderer.prepareXhtml(formalCourseModel());

        assertThat(prepared).doesNotContain("!important", "*{font-family:");
    }

    private PaperDocumentModel model() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        TemplateFormat format = new TemplateFormatCodec(mapper).defaults();
        return new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(1L, "Structured Paper", PaperType.course, PaperStatus.draft,
                        "Student", "College", "Teacher"),
                new PaperDocumentModel.TemplateInfo(1L, 1L, "1", mapper.readTree("[]")), format,
                List.of(new PaperDocumentModel.ChapterItem(2L, null, 1, 0, "Introduction",
                        mapper.readTree("""
                                {"type":"doc","content":[
                                  {"type":"paragraph","content":[
                                    {"type":"text","text":"Body content 中文正文 "},
                                    {"type":"citation","attrs":{"referenceId":9}}
                                  ]},
                                  {"type":"image","attrs":{"resourceId":4,"caption":"Figure 1","alignment":"center","widthPercent":40}},
                                  {"type":"table","attrs":{"tableStyle":"three-line","caption":"Table 1"},"content":[
                                    {"type":"tableRow","content":[
                                      {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"Metric"}]}]},
                                      {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"98%"}]}]}
                                    ]}
                                  ]}
                                ]}
                                """), true, true)),
                List.of(new PaperDocumentModel.ResourceItem(4L, 2L, "image/png", "figure.png",
                        "figure.png", "Figure 1")),
                List.of(new PaperDocumentModel.ReferenceItem(9L, "Author", "Reference", "Journal", 2026,
                        "1", "2", "3-4", null, 1)), Map.of(9L, 1));
    }

    private PaperDocumentModel formalCourseModel() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        TemplateFormat format = new TemplateFormatCodec(mapper).defaults();
        var empty = mapper.readTree("{\"type\":\"doc\",\"content\":[]}");
        var studentBody = mapper.readTree("""
                {"type":"doc","content":[
                  {"type":"heading","attrs":{"level":1},"content":[{"type":"text","text":"学生自定一级标题"}]},
                  {"type":"paragraph","content":[{"type":"text","text":"课程目的中文正文。"}]},
                  {"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"学生自定二级标题"}]},
                  {"type":"paragraph","content":[{"type":"text","text":"模型原理中文正文。"}]},
                  {"type":"heading","attrs":{"level":3},"content":[{"type":"text","text":"学生自定三级标题"}]},
                  {"type":"paragraph","content":[{"type":"text","text":"分析过程中文正文。"}]}
                ]}
                """);
        return new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(
                        2L, "课程设计标题唯一值", PaperType.course, PaperStatus.draft,
                        "张同学", "计算机与人工智能学院", "",
                        "", "计算机科学与技术", "42410001", "2024级",
                        "COURSE_REPORT", null, null, "机器学习实训",
                        "2025-2026学年", "第2学期"),
                new PaperDocumentModel.TemplateInfo(
                        3L, 7L, "swufe-course-2026.1", mapper.readTree("[]")),
                format,
                List.of(
                        courseChapter(90L, null, 1, 90, "禁止显示的参考文献容器", "references", empty, false),
                        courseChapter(1L, null, 1, 1, "禁止显示的封面容器", "cover", empty, false),
                        courseChapter(20L, null, 1, 20, "禁止显示的正文容器", "body", empty, false),
                        courseChapter(10L, null, 1, 10, "禁止显示的摘要容器", "report_summary", empty, false),
                        courseChapter(14L, 10L, 2, 14, "禁止显示的摘要叶标题四", "summary_code_lines",
                                richText(mapper, "678 行"), true),
                        courseChapter(21L, 20L, 2, 21, "报告正文（标题与内容由学生自行确定）",
                                "report_body", studentBody, true),
                        courseChapter(11L, 10L, 2, 11, "禁止显示的摘要叶标题一", "summary_methods",
                                richText(mapper, "支持向量机"), true),
                        courseChapter(12L, 10L, 2, 12, "禁止显示的摘要叶标题二",
                                "summary_best_performance", richText(mapper, "准确率 98.7%"), true),
                        courseChapter(13L, 10L, 2, 13, "禁止显示的摘要叶标题三", "summary_word_count",
                                richText(mapper, "12345 字"), true)),
                List.of(),
                List.of(),
                Map.of());
    }

    private PaperDocumentModel.ChapterItem courseChapter(
            Long id,
            Long parentId,
            int level,
            int sortOrder,
            String title,
            String sectionKey,
            com.fasterxml.jackson.databind.JsonNode content,
            boolean editable) {
        return new PaperDocumentModel.ChapterItem(
                id, parentId, level, sortOrder, title, sectionKey, content, true, editable);
    }

    private com.fasterxml.jackson.databind.JsonNode richText(ObjectMapper mapper, String value) throws Exception {
        return mapper.readTree("""
                {"type":"doc","content":[{"type":"paragraph","content":[{"type":"text","text":"%s"}]}]}
                """.formatted(value));
    }
}

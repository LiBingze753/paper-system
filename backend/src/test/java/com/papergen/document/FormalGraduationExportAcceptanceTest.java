package com.papergen.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.PaperType;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FormalGraduationExportAcceptanceTest {
    @Test
    void generatesInspectableFormalDocxPdfAndXhtmlArtifacts() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        TemplateFormat format = formalFormat();
        JsonNode empty = mapper.readTree("{\"type\":\"doc\",\"content\":[]}");
        JsonNode abstractZh = doc(mapper, "本文围绕在线论文规范化编辑与正式导出展开研究，设计了语义化模板、结构化文献和同源渲染机制，并通过自动化测试验证系统能够稳定生成规范文档。");
        JsonNode keywordsZh = doc(mapper, "论文编辑；模板系统；文档导出；格式规范");
        JsonNode abstractEn = doc(mapper, "This thesis studies standards-aware online thesis editing and formal document export. It introduces semantic sections, structured references and unified rendering, and verifies the workflow through automated acceptance tests.");
        JsonNode keywordsEn = doc(mapper, "thesis editing; template system; document export; formatting");
        JsonNode body = doc(mapper, "论文系统以冻结模板版本为基础，将编辑内容、封面元数据与参考文献统一装配为文档模型。Web 预览、DOCX 与 PDF 均从该模型生成，避免多套输出逻辑产生版式漂移。");
        PaperDocumentModel model = new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(1L, "面向规范约束的在线论文编辑与导出系统",
                        PaperType.graduation, PaperStatus.draft, "张同学", "计算机与人工智能学院", "王老师",
                        "An Online Thesis Editing and Export System with Formatting Constraints",
                        "计算机科学与技术", "42310001", "2023级", "THESIS", 2026, 7),
                new PaperDocumentModel.TemplateInfo(1L, 1L, "2.0.0", mapper.readTree("[]")), format,
                List.of(
                        chapter(1, null, 1, 0, "封面", "cover", empty, false),
                        chapter(2, null, 1, 1, "声明", "originality", empty, false),
                        chapter(3, null, 1, 2, "摘要", "abstract_zh", abstractZh, true),
                        chapter(4, null, 1, 3, "关键词", "keywords_zh", keywordsZh, true),
                        chapter(5, null, 1, 4, "ABSTRACT", "abstract_en", abstractEn, true),
                        chapter(6, null, 1, 5, "KEY WORDS", "keywords_en", keywordsEn, true),
                        chapter(7, null, 1, 6, "目录", "toc", empty, false),
                        chapter(8, null, 1, 7, "正文", "body", empty, false),
                        chapter(9, 8L, 2, 8, "1 绪论", "chapter_1", body, true),
                        chapter(10, 8L, 2, 9, "2 系统设计", "chapter_2", body, true),
                        chapter(11, 8L, 2, 10, "3 实现与验证", "chapter_3", body, true),
                        chapter(12, 8L, 2, 11, "4 结论", "chapter_4", body, true),
                        chapter(13, null, 1, 12, "参考文献", "references", empty, false),
                        chapter(14, null, 1, 13, "附录", "appendix", doc(mapper, "附录列出验收测试与数据结构。"), true),
                        chapter(15, null, 1, 14, "致谢", "acknowledgements", doc(mapper, "感谢指导教师在论文写作与系统实现过程中给予的帮助。"), true),
                        chapter(16, null, 1, 15, "封底", "back_cover", empty, false)),
                List.of(),
                List.of(new PaperDocumentModel.ReferenceItem(1L, "张三", "数字化论文写作研究", "教育信息化",
                        2025, "12", "3", "1-10", null, 1, "J", null, null, null, null,
                        "张三. 数字化论文写作研究[J]. 教育信息化, 2025, 12(3): 1-10.")),
                Map.of(1L, 1));

        Path output = Path.of("target", "acceptance");
        Files.createDirectories(output);
        String xhtml = new XhtmlPaperRenderer().render(model);
        byte[] docx = new DocxPaperRenderer(output.toString()).render(model);
        byte[] pdf = new PdfPaperRenderer(new XhtmlPaperRenderer(), output.toString(), "").render(model);
        Files.writeString(output.resolve("swufe-graduation-thesis.xhtml"), xhtml);
        Files.write(output.resolve("swufe-graduation-thesis.docx"), docx);
        Files.write(output.resolve("swufe-graduation-thesis.pdf"), pdf);

        assertThat(xhtml).contains("本科毕业论文原创性及知识产权声明", "目录", "参考文献");
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(docx))) {
            assertThat(document.getAllPictures()).hasSize(2);
            assertThat(document.getDocument().xmlText()).contains("TOC");
        }
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertThat(document.getNumberOfPages()).isGreaterThanOrEqualTo(8);
            assertThat(new PDFTextStripper().getText(document))
                    .contains("在线论文编辑与导出系统", "原创性及知识产权声明", "参考文献");
        }
    }

    private static PaperDocumentModel.ChapterItem chapter(long id, Long parent, int level, int order,
                                                           String title, String key, JsonNode content, boolean editable) {
        return new PaperDocumentModel.ChapterItem(id, parent, level, order, title, key, content, true, editable);
    }

    private static JsonNode doc(ObjectMapper mapper, String value) throws Exception {
        return mapper.readTree("{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":"
                + mapper.writeValueAsString(value) + "}]}]}");
    }

    private static TemplateFormat formalFormat() {
        var body = new TemplateFormat.ParagraphStyle("宋体", "Times New Roman", 12, false,
                "justify", 1.5, 2, 0, 0);
        var headings = new TemplateFormat.HeadingStyles(
                new TemplateFormat.ParagraphStyle("华文中宋", "Times New Roman", 22, true,
                        "center", 1.5, 0, 54, 36),
                new TemplateFormat.ParagraphStyle("黑体", "Times New Roman", 15, true,
                        "left", 1.5, 0, 18, 18),
                new TemplateFormat.ParagraphStyle("黑体", "Times New Roman", 12, true,
                        "left", 1.5, 0, 18, 18));
        return new TemplateFormat(
                new TemplateFormat.Page("A4", new TemplateFormat.Margins(30, 30, 30, 30), 15, 15, true),
                body, headings,
                new TemplateFormat.Header(false, "", "宋体", "Times New Roman", 9, "center"),
                new TemplateFormat.Footer(true, "", "宋体", "Times New Roman", 9, "center",
                        new TemplateFormat.PageNumber(true, "decimal", 1, "center")),
                new TemplateFormat.ReferenceStyle("西财本科毕业论文规范", "宋体", "Times New Roman",
                        12, 1.5, 2));
    }
}

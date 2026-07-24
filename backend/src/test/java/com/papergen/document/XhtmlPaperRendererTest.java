package com.papergen.document;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.common.BizException;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.PaperType;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class XhtmlPaperRendererTest {
    @Test
    void rendersEscapedRichContentTablesImagesCitationsAndReferences() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        TemplateFormat format = new TemplateFormatCodec(mapper).defaults();
        PaperDocumentModel model = new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(1L, "<script>alert(1)</script>论文", PaperType.course,
                        PaperStatus.draft, "张同学", "计算机学院", "王老师"),
                new PaperDocumentModel.TemplateInfo(3L, 7L, "1.0.0", mapper.readTree("[]")),
                format,
                List.of(new PaperDocumentModel.ChapterItem(2L, null, 1, 0, "正文 & 方法",
                        mapper.readTree("""
                                {"type":"doc","content":[
                                  {"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"实验"}]},
                                  {"type":"paragraph","content":[
                                    {"type":"text","text":"<b>不是 HTML</b> ","marks":[{"type":"bold"}]},
                                    {"type":"citation","attrs":{"referenceId":9}}
                                  ]},
                                  {"type":"image","attrs":{"resourceId":4,"caption":"图 1","alignment":"center","widthPercent":60}},
                                  {"type":"table","attrs":{"tableStyle":"three-line","caption":"表 1"},"content":[
                                    {"type":"tableRow","content":[{"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"数据"}]}]}]}
                                  ]}
                                ]}
                                """), true, true)),
                List.of(new PaperDocumentModel.ResourceItem(4L, 2L, "image/png", "figure.png", "safe.png", "图 1")),
                List.of(new PaperDocumentModel.ReferenceItem(9L, "作者", "文献", "期刊", 2026,
                        "1", "2", "3-4", null, 1)),
                Map.of(9L, 1));

        String xhtml = new XhtmlPaperRenderer().render(model);

        assertThat(xhtml).startsWith("<!DOCTYPE html>");
        assertThat(xhtml).contains("&lt;script&gt;alert(1)&lt;/script&gt;论文");
        assertThat(xhtml).doesNotContain("<script>");
        assertThat(xhtml).contains("正文 &amp; 方法", "<strong>&lt;b&gt;不是 HTML&lt;/b&gt; </strong>");
        assertThat(xhtml).contains("class=\"citation\">[1]</span>");
        assertThat(xhtml).contains("data-resource-id=\"4\"", "class=\"academic-table three-line\"");
        assertThat(xhtml).contains("参考文献", "[1] 作者. 文献");
        assertThat(xhtml).contains("@page", "size:A4");
    }

    @Test
    void rendersFormalGraduationSectionsOnceInNormativeOrder() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        TemplateFormat defaults = new TemplateFormatCodec(mapper).defaults();
        TemplateFormat format = new TemplateFormat(
                new TemplateFormat.Page("A4", new TemplateFormat.Margins(30, 30, 30, 30), 15, 15, true),
                defaults.body(), defaults.headings(), defaults.header(), defaults.footer(), defaults.references());
        var empty = mapper.readTree("{\"type\":\"doc\",\"content\":[]}");
        var text = mapper.readTree("{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"内容\"}]}]}");
        PaperDocumentModel model = new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(1L, "规范论文", PaperType.graduation, PaperStatus.draft,
                        "张同学", "计算机学院", "王老师", "Formal Thesis", "计算机科学", "42310001",
                        "2023级", "THESIS", 2026, 7),
                new PaperDocumentModel.TemplateInfo(1L, 1L, "2.0.0", mapper.readTree("[]")), format,
                List.of(
                        new PaperDocumentModel.ChapterItem(1L, null, 1, 0, "封面", "cover", empty, true, false),
                        new PaperDocumentModel.ChapterItem(2L, null, 1, 1, "声明", "originality", empty, true, false),
                        new PaperDocumentModel.ChapterItem(3L, null, 1, 2, "摘要", "abstract_zh", text, true, true),
                        new PaperDocumentModel.ChapterItem(4L, null, 1, 3, "关键词", "keywords_zh", text, true, true),
                        new PaperDocumentModel.ChapterItem(5L, null, 1, 4, "ABSTRACT", "abstract_en", text, true, true),
                        new PaperDocumentModel.ChapterItem(6L, null, 1, 5, "KEY WORDS", "keywords_en", text, true, true),
                        new PaperDocumentModel.ChapterItem(7L, null, 1, 6, "目录", "toc", empty, true, false),
                        new PaperDocumentModel.ChapterItem(8L, null, 1, 7, "正文", "body", empty, true, false),
                        new PaperDocumentModel.ChapterItem(9L, 8L, 2, 8, "1 绪论", "chapter_1", text, true, true),
                        new PaperDocumentModel.ChapterItem(10L, null, 1, 9, "参考文献", "references", empty, true, false),
                        new PaperDocumentModel.ChapterItem(11L, null, 1, 10, "致谢", "acknowledgements", text, true, true),
                        new PaperDocumentModel.ChapterItem(12L, null, 1, 11, "封底", "back_cover", empty, true, false)),
                List.of(), List.of(new PaperDocumentModel.ReferenceItem(20L, "张三", "研究", "期刊",
                        2026, null, null, null, null, 1, "J", null, null, null, null,
                        "张三. 研究[J]. 期刊, 2026.")), Map.of(20L, 1));

        String xhtml = new XhtmlPaperRenderer().render(model);

        assertThat(xhtml).contains("本科毕业论文", "本科毕业论文原创性及知识产权声明",
                "data-section-key=\"toc\"", "target-counter(attr(href),page)", "光华铁树");
        assertThat(xhtml).containsOnlyOnce("<section class=\"cover-page formal-cover\">");
        assertThat(xhtml).containsOnlyOnce("id=\"references\"");
        assertThat(xhtml.indexOf("<section class=\"cover-page formal-cover\">"))
                .isLessThan(xhtml.indexOf("<section class=\"originality-page\">"));
        assertThat(xhtml.indexOf("<section class=\"toc-page\""))
                .isLessThan(xhtml.indexOf("id=\"chapter-9\""));
        assertThat(xhtml).contains("margin:30mm 30mm 30mm 30mm");
    }

    @Test
    void rendersFormalCourseCoverSummaryAndStudentDefinedHeadingHierarchy() throws Exception {
        String xhtml = new XhtmlPaperRenderer().render(formalCourseModel(false));

        assertThat(xhtml).contains("<body class=\"course-paper\">");
        assertThat(xhtml).containsOnlyOnce("<section class=\"course-cover\">");
        assertThat(xhtml).containsOnlyOnce("<section class=\"course-report-summary\">");
        assertThat(xhtml).containsOnlyOnce("<main class=\"course-body course-content\">");
        assertInOrder(xhtml,
                "<section class=\"course-cover\">",
                "<section class=\"course-report-summary\">",
                "<main class=\"course-body course-content\">",
                "data-section-key=\"report_body\"",
                "学生自定一级标题",
                "学生自定二级标题",
                "学生自定三级标题");

        assertThat(xhtml).contains(
                "<dt>题目</dt><dd>课程设计标题唯一值</dd>",
                "<dt>课程名称</dt><dd>《机器学习实训》</dd>",
                "<dt>学生学号</dt><dd>42410001</dd>",
                "<dt>学生姓名</dt><dd>张同学</dd>",
                "<dt>学院</dt><dd>计算机与人工智能学院</dd>",
                "<dt>年级专业</dt><dd>2024级 计算机科学与技术</dd>",
                "<dt>学年学期</dt><dd>2025-2026学年 第2学期</dd>",
                "<div class=\"course-review-box\">",
                "<span class=\"course-review-comment\">评语：</span>",
                "<span class=\"course-review-score\">得分：</span>",
                "<span class=\"course-review-signature\">评阅教师签字：</span>",
                "<span class=\"course-review-date\">____年__月</span>");
        String cover = between(xhtml, "<section class=\"course-cover\">", "</section>");
        assertThat(cover).containsOnlyOnce("课程设计标题唯一值");
        assertThat(xhtml).containsOnlyOnce("《机器学习实训》");

        String summary = between(xhtml,
                "<table class=\"course-summary-table\">",
                "</table>");
        assertThat(count(summary, "<tr>")).isEqualTo(4);
        assertInOrder(summary,
                "主要模型方法", "支持向量机与随机森林",
                "模型的最佳性能", "准确率 98.7%",
                "报告总字数", "12345 字",
                "代码行数", "678 行");
        assertThat(xhtml).containsOnlyOnce("报告摘要");
        assertThat(xhtml).containsOnlyOnce("报告正文");
        assertThat(xhtml).containsOnlyOnce("学生自定一级标题");
        assertThat(xhtml).containsOnlyOnce("学生自定二级标题");
        assertThat(xhtml).containsOnlyOnce("学生自定三级标题");
        assertThat(xhtml).doesNotContain(
                "一、课程设计目的介绍",
                "二、选用的机器学习模型原理性介绍",
                "三、模型构建和数据分析过程",
                "四、课程设计总结");
        assertThat(xhtml).doesNotContain(
                "禁止显示的封面容器",
                "禁止显示的摘要容器",
                "禁止显示的正文容器",
                "禁止显示的参考文献容器",
                "禁止显示的摘要叶标题");

        assertThat(xhtml).contains(
                "<ul><li><p>第一项列表</p><p>第一项补充段落</p></li><li><p>第二项列表</p></li></ul>",
                "<ol start=\"3\"><li><p>第三项步骤</p></li><li><p>第四项步骤</p></li></ol>",
                "<table class=\"academic-table grid\">",
                "<th><p>指标</p></th>", "<td><p>98.7%</p></td>");
        assertThat(xhtml).doesNotContain("<h1>参考文献</h1>", "id=\"course-references\"");

        assertThat(xhtml).contains(
                "@page{size:A4;margin:20mm 31.7mm 4.3mm 31.7mm}",
                "body.course-paper{margin:0;color:#111;font-family:'STSONG','宋体','PaperCJK','times',serif;font-size:12pt;line-height:18pt;text-align:justify}",
                ".course-content p{margin:4pt 0;text-indent:0}",
                ".course-content h1{font-family:'STSONG','宋体','PaperCJK',serif;font-size:16pt;font-weight:700;line-height:24pt;margin:6pt 0;text-indent:0}",
                ".course-content h2{font-family:'STSONG','宋体','PaperCJK',serif;font-size:14pt;font-weight:700;line-height:21pt;margin:10pt 0 4pt;text-indent:0}",
                ".course-content h3{font-family:'STSONG','宋体','PaperCJK',serif;font-size:12pt;font-weight:700;line-height:1;margin:4pt 0 2pt;text-indent:0}",
                ".course-content figcaption,.course-content .academic-table caption{font-family:'STSONG','宋体','PaperCJK',serif;font-size:10.5pt;font-style:italic;font-weight:400;text-align:center;margin:2pt 0 12pt}",
                ".course-content ul,.course-content ol{margin:2pt 0;padding-left:42.5pt}",
                ".course-content li{margin:2pt 0;text-indent:-18pt}",
                ".course-content li>p{margin:2pt 0;text-indent:0}",
                ".course-content li>p:first-child{display:inline}",
                ".course-review-box{position:relative;height:103mm",
                ".course-content .academic-table th{background:#D9E2F3",
                ".course-content .academic-table th,.course-content .academic-table td{border:0");
        assertThat(xhtml).doesNotContain(":not(");
        assertThat(xhtml).doesNotContain(
                "@top-center", "@bottom-center", "counter(page)", "running-header", "running-footer");

        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        assertThat(factory.newDocumentBuilder().parse(
                new ByteArrayInputStream(xhtml.getBytes(StandardCharsets.UTF_8))).getDocumentElement().getLocalName())
                .isEqualTo("html");
    }

    @Test
    void rendersFormalCourseLogoAsProgrammaticallyGrayscaledDataUri() throws Exception {
        String xhtml = new XhtmlPaperRenderer().render(formalCourseModel(false));
        Matcher matcher = Pattern.compile("class=\"course-logo\" src=\"(data:image/png;base64,[^\"]+)\"")
                .matcher(xhtml);

        assertThat(matcher.find()).isTrue();
        String dataUri = matcher.group(1);
        BufferedImage rendered = ImageIO.read(new ByteArrayInputStream(
                Base64.getDecoder().decode(dataUri.substring(dataUri.indexOf(',') + 1))));
        assertThat(rendered).isNotNull();
        assertThat(hasColoredPixel(rendered)).isFalse();

        try (InputStream input = getClass().getClassLoader()
                .getResourceAsStream("thesis/swufe-course-logo.jpeg")) {
            assertThat(input).isNotNull();
            assertThat(hasColoredPixel(ImageIO.read(input))).isTrue();
        }
    }

    @Test
    void rejectsMissingMandatoryFormalCourseLogo() throws Exception {
        var method = XhtmlPaperRenderer.class.getDeclaredMethod("grayscaleAssetData", String.class);
        method.setAccessible(true);

        InvocationTargetException error = assertThrows(
                InvocationTargetException.class,
                () -> method.invoke(new XhtmlPaperRenderer(), "thesis/missing-course-logo.jpeg"));

        assertThat(error.getCause()).isInstanceOf(BizException.class);
        assertThat(error.getCause().getMessage()).contains("校徽");
    }

    @Test
    void rendersFormalCourseReferencesOnlyWhenStructuredReferencesExist() throws Exception {
        String xhtml = new XhtmlPaperRenderer().render(formalCourseModel(true));

        assertThat(xhtml).containsOnlyOnce("id=\"course-references\"");
        assertThat(xhtml).containsOnlyOnce("<h1>参考文献</h1>");
        assertThat(xhtml).contains("[1] 张三. 可解释机器学习[J]. 软件学报, 2026.");
        assertInOrder(xhtml,
                "data-section-key=\"report_body\"",
                "id=\"course-references\"");
        assertThat(xhtml).doesNotContain("禁止显示的参考文献容器");
    }

    @Test
    void selectsFormalCourseRendererOnlyForExactCourseTypeAndVersion() throws Exception {
        PaperDocumentModel formal = formalCourseModel(false);
        PaperDocumentModel wrongVersion = new PaperDocumentModel(
                formal.paper(),
                new PaperDocumentModel.TemplateInfo(
                        formal.template().templateId(),
                        formal.template().versionId(),
                        "swufe-course-2026.2",
                        formal.template().structure()),
                formal.format(), formal.chapters(), formal.resources(), formal.references(), formal.referenceNumbers());
        PaperDocumentModel wrongType = new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(
                        formal.paper().id(), formal.paper().title(), PaperType.project, formal.paper().status(),
                        formal.paper().studentName(), formal.paper().collegeName(), formal.paper().teacherName(),
                        formal.paper().titleEn(), formal.paper().majorName(), formal.paper().studentNumber(),
                        formal.paper().gradeName(), formal.paper().workType(), formal.paper().completionYear(),
                        formal.paper().completionMonth(), formal.paper().courseName(),
                        formal.paper().academicYear(), formal.paper().semester()),
                formal.template(), formal.format(), formal.chapters(), formal.resources(),
                formal.references(), formal.referenceNumbers());

        String legacyCourse = new XhtmlPaperRenderer().render(wrongVersion);
        String project = new XhtmlPaperRenderer().render(wrongType);

        assertThat(legacyCourse).contains("<div class=\"cover-type\">课程论文</div>")
                .contains("第一项列表", "第三项步骤")
                .doesNotContain("<body class=\"course-paper\">", "<ul>", "<ol");
        assertThat(project).contains("<div class=\"cover-type\">项目论文</div>")
                .doesNotContain("<body class=\"course-paper\">");
    }

    private PaperDocumentModel formalCourseModel(boolean withReferences) throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        TemplateFormat format = new TemplateFormatCodec(mapper).defaults();
        var empty = mapper.readTree("{\"type\":\"doc\",\"content\":[]}");
        var methods = richText(mapper, "支持向量机与随机森林");
        var best = richText(mapper, "准确率 98.7%");
        var words = richText(mapper, "12345 字");
        var lines = richText(mapper, "678 行");
        var reportBody = mapper.readTree("""
                {"type":"doc","content":[
                  {"type":"heading","attrs":{"level":1},"content":[{"type":"text","text":"学生自定一级标题"}]},
                  {"type":"paragraph","content":[{"type":"text","text":"课程目的正文。"}]},
                  {"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"学生自定二级标题"}]},
                  {"type":"heading","attrs":{"level":3},"content":[{"type":"text","text":"学生自定三级标题"}]},
                  {"type":"bulletList","content":[
                    {"type":"listItem","content":[
                      {"type":"paragraph","content":[{"type":"text","text":"第一项列表"}]},
                      {"type":"paragraph","content":[{"type":"text","text":"第一项补充段落"}]}
                    ]},
                    {"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"第二项列表"}]}]}
                  ]},
                  {"type":"orderedList","attrs":{"start":3},"content":[
                    {"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"第三项步骤"}]}]},
                    {"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"第四项步骤"}]}]}
                  ]},
                  {"type":"table","attrs":{"tableStyle":"grid","caption":"表 1 模型性能"},"content":[
                    {"type":"tableRow","content":[
                      {"type":"tableHeader","content":[{"type":"paragraph","content":[{"type":"text","text":"指标"}]}]},
                      {"type":"tableHeader","content":[{"type":"paragraph","content":[{"type":"text","text":"数值"}]}]}
                    ]},
                    {"type":"tableRow","content":[
                      {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"准确率"}]}]},
                      {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"98.7%"}]}]}
                    ]}
                  ]},
                  {"type":"image","attrs":{"resourceId":41,"caption":"图 1 模型性能","alignment":"center","widthPercent":55}}
                ]}
                """);
        List<PaperDocumentModel.ChapterItem> chapters = List.of(
                chapter(90L, null, 1, 90, "禁止显示的参考文献容器", "references", empty, false),
                chapter(1L, null, 1, 1, "禁止显示的封面容器", "cover", empty, false),
                chapter(13L, 10L, 2, 13, "禁止显示的摘要叶标题三", "summary_word_count", words, true),
                chapter(20L, null, 1, 20, "禁止显示的正文容器", "body", empty, false),
                chapter(10L, null, 1, 10, "禁止显示的摘要容器", "report_summary", empty, false),
                chapter(14L, 10L, 2, 14, "禁止显示的摘要叶标题四", "summary_code_lines", lines, true),
                chapter(21L, 20L, 2, 21, "报告正文（标题与内容由学生自行确定）",
                        "report_body", reportBody, true),
                chapter(11L, 10L, 2, 11, "禁止显示的摘要叶标题一", "summary_methods", methods, true),
                chapter(12L, 10L, 2, 12, "禁止显示的摘要叶标题二",
                        "summary_best_performance", best, true));
        List<PaperDocumentModel.ReferenceItem> references = withReferences
                ? List.of(new PaperDocumentModel.ReferenceItem(
                        99L, "张三", "可解释机器学习", "软件学报", 2026,
                        null, null, null, null, 1, "J", null, null, null, null,
                        "张三. 可解释机器学习[J]. 软件学报, 2026."))
                : List.of();
        return new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(
                        1L, "课程设计标题唯一值", PaperType.course, PaperStatus.draft,
                        "张同学", "计算机与人工智能学院", "不应显示的教师",
                        "", "计算机科学与技术", "42410001", "2024级",
                        "COURSE_REPORT", null, null, "《《机器学习实训》》",
                        "2025-2026学年", "第2学期"),
                new PaperDocumentModel.TemplateInfo(
                        3L, 7L, "swufe-course-2026.1", mapper.readTree("[]")),
                format,
                chapters,
                List.of(new PaperDocumentModel.ResourceItem(
                        41L, 21L, "image/png", "course-figure.png", "course-figure.png", "图 1 模型性能")),
                references,
                withReferences ? Map.of(99L, 1) : Map.of());
    }

    private PaperDocumentModel.ChapterItem chapter(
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

    private static void assertInOrder(String value, String... parts) {
        int previous = -1;
        for (String part : parts) {
            int next = value.indexOf(part, previous + 1);
            assertThat(next).as("position of %s", part).isGreaterThan(previous);
            previous = next;
        }
    }

    private static String between(String value, String start, String end) {
        int from = value.indexOf(start);
        int to = value.indexOf(end, from);
        assertThat(from).isGreaterThanOrEqualTo(0);
        assertThat(to).isGreaterThan(from);
        return value.substring(from, to + end.length());
    }

    private static int count(String value, String needle) {
        int count = 0;
        int index = 0;
        while ((index = value.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
    }

    private static boolean hasColoredPixel(BufferedImage image) {
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int rgb = image.getRGB(x, y);
                int red = (rgb >> 16) & 0xff;
                int green = (rgb >> 8) & 0xff;
                int blue = rgb & 0xff;
                if (red != green || green != blue) return true;
            }
        }
        return false;
    }
}

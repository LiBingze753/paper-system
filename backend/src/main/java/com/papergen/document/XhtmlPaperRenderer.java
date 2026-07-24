package com.papergen.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.papergen.common.BizException;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

@Component
public class XhtmlPaperRenderer {
    public String render(PaperDocumentModel model) {
        if (model.paper().paperType() == com.papergen.domain.PaperType.graduation) {
            return renderGraduation(model);
        }
        if (isFormalCourse(model)) return renderFormalCourse(model);
        StringBuilder html = new StringBuilder(16_384);
        html.append("<!DOCTYPE html><html xmlns=\"http://www.w3.org/1999/xhtml\"><head>")
                .append("<meta charset=\"UTF-8\"/><title>").append(text(model.paper().title())).append("</title>")
                .append("<style>").append(styles(model.format())).append("</style></head><body>");
        renderHeader(html, model.format());
        renderCover(html, model);
        html.append("<main class=\"paper-body\">");
        for (PaperDocumentModel.ChapterItem chapter : model.chapters()) {
            html.append("<section class=\"chapter level-").append(chapter.level()).append("\" data-chapter-id=\"")
                    .append(chapter.id()).append("\">")
                    .append("<h").append(Math.min(3, Math.max(1, chapter.level()))).append(" class=\"chapter-title\">")
                    .append(text(chapter.title())).append("</h").append(Math.min(3, Math.max(1, chapter.level()))).append('>');
            for (JsonNode node : chapter.content().path("content")) renderNode(html, node, model);
            html.append("</section>");
        }
        renderReferences(html, model);
        html.append("</main>");
        renderFooter(html, model.format());
        return html.append("</body></html>").toString();
    }

    private boolean isFormalCourse(PaperDocumentModel model) {
        return model.paper().paperType() == com.papergen.domain.PaperType.course
                && CoursePaperComplianceValidator.FORMAL_TEMPLATE_VERSION.equals(model.template().version());
    }

    private String renderFormalCourse(PaperDocumentModel model) {
        StringBuilder html = new StringBuilder(24_576);
        html.append("<!DOCTYPE html><html xmlns=\"http://www.w3.org/1999/xhtml\"><head>")
                .append("<meta charset=\"UTF-8\"/><title>").append(text(model.paper().title())).append("</title>")
                .append("<style>").append(courseStyles()).append("</style></head><body class=\"course-paper\">");
        renderCourseCover(html, model);
        renderCourseSummary(html, model);
        html.append("<main class=\"course-body course-content\"><h1 class=\"course-report-label\">报告正文</h1>");
        renderCourseBody(html, model);
        renderCourseReferences(html, model);
        html.append("</main>");
        return html.append("</body></html>").toString();
    }

    private void renderCourseCover(StringBuilder html, PaperDocumentModel model) {
        PaperDocumentModel.PaperInfo paper = model.paper();
        html.append("<section class=\"course-cover\"><img class=\"course-logo\" src=\"")
                .append(grayscaleAssetData("thesis/swufe-course-logo.jpeg"))
                .append("\" alt=\"西南财经大学校徽\"/>")
                .append("<div class=\"course-cover-content\"><div class=\"course-school-cn\">西南财经大学</div>")
                .append("<div class=\"course-school-en\">Southwestern University of Finance and Economics</div>")
                .append("<div class=\"course-report-name\">课程设计报告</div>")
                .append("<dl class=\"course-cover-fields\">");
        coverField(html, "题目", normalizeCoverValue(paper.title()));
        coverField(html, "课程名称", bookTitle(normalizeCoverValue(paper.courseName())));
        coverField(html, "学生学号", normalizeCoverValue(paper.studentNumber()));
        coverField(html, "学生姓名", normalizeCoverValue(paper.studentName()));
        coverField(html, "学院", normalizeCoverValue(paper.collegeName()));
        coverField(html, "年级专业", joinCoverValues(paper.gradeName(), paper.majorName()));
        coverField(html, "学年学期", joinCoverValues(paper.academicYear(), paper.semester()));
        html.append("</dl><div class=\"course-review-box\">")
                .append("<span class=\"course-review-comment\">评语：</span>")
                .append("<div class=\"course-review-space\"></div>")
                .append("<span class=\"course-review-score\">得分：</span>")
                .append("<span class=\"course-review-signature\">评阅教师签字：</span>")
                .append("<span class=\"course-review-date\">____年__月</span>")
                .append("</div></div></section>");
    }

    private String normalizeCoverValue(String value) {
        return value == null ? "" : value.replaceAll("[\\r\\n\\t]+", " ").trim();
    }

    private String bookTitle(String value) {
        String unwrapped = value;
        while (unwrapped.length() >= 2 && unwrapped.startsWith("《") && unwrapped.endsWith("》")) {
            unwrapped = unwrapped.substring(1, unwrapped.length() - 1).trim();
        }
        return unwrapped.isBlank() ? "" : "《" + unwrapped + "》";
    }

    private String joinCoverValues(String first, String second) {
        String normalizedFirst = normalizeCoverValue(first);
        String normalizedSecond = normalizeCoverValue(second);
        if (normalizedFirst.isBlank()) return normalizedSecond;
        if (normalizedSecond.isBlank()) return normalizedFirst;
        return normalizedFirst + " " + normalizedSecond;
    }

    private void renderCourseSummary(StringBuilder html, PaperDocumentModel model) {
        html.append("<section class=\"course-report-summary\"><h1 class=\"course-report-label\">报告摘要</h1>")
                .append("<table class=\"course-summary-table\"><tbody>");
        renderCourseSummaryRow(html, model, "主要模型方法", "summary_methods");
        renderCourseSummaryRow(html, model, "模型的最佳性能", "summary_best_performance");
        renderCourseSummaryRow(html, model, "报告总字数", "summary_word_count");
        renderCourseSummaryRow(html, model, "代码行数", "summary_code_lines");
        html.append("</tbody></table></section>");
    }

    private void renderCourseSummaryRow(
            StringBuilder html,
            PaperDocumentModel model,
            String label,
            String sectionKey) {
        html.append("<tr><th>").append(label).append("</th><td>");
        PaperDocumentModel.ChapterItem chapter = findChapter(model, sectionKey);
        if (chapter != null && chapter.content() != null) {
            for (JsonNode node : chapter.content().path("content")) renderCourseNode(html, node, model);
        }
        html.append("</td></tr>");
    }

    private void renderCourseBody(StringBuilder html, PaperDocumentModel model) {
        html.append("<section class=\"course-section\" data-section-key=\"report_body\">");
        PaperDocumentModel.ChapterItem chapter = findChapter(model, "report_body");
        if (chapter != null && chapter.content() != null) {
            for (JsonNode node : chapter.content().path("content")) renderCourseNode(html, node, model);
        }
        html.append("</section>");
    }

    private void renderCourseReferences(StringBuilder html, PaperDocumentModel model) {
        if (model.references().isEmpty()) return;
        html.append("<section id=\"course-references\" class=\"course-references\"><h1>参考文献</h1><ol>");
        for (PaperDocumentModel.ReferenceItem reference : model.references()) {
            Integer number = model.referenceNumbers().get(reference.id());
            html.append("<li value=\"").append(number).append("\">[").append(number).append("] ")
                    .append(text(formatReference(reference))).append("</li>");
        }
        html.append("</ol></section>");
    }

    private String renderGraduation(PaperDocumentModel model) {
        StringBuilder html = new StringBuilder(24_576);
        html.append("<!DOCTYPE html><html xmlns=\"http://www.w3.org/1999/xhtml\"><head>")
                .append("<meta charset=\"UTF-8\"/><title>").append(text(model.paper().title())).append("</title>")
                .append("<style>").append(styles(model.format())).append("</style></head><body class=\"graduation-paper\">");
        renderFormalCover(html, model);
        renderOriginality(html, model);
        renderAbstractPage(html, model, "abstract_zh", "keywords_zh", "摘要", "关键词", false);
        renderAbstractPage(html, model, "abstract_en", "keywords_en", "ABSTRACT", "KEY WORDS", true);
        renderToc(html, model);
        html.append("<main class=\"paper-body body-pages\">");
        for (PaperDocumentModel.ChapterItem chapter : bodyChapters(model)) renderChapter(html, chapter, model);
        renderReferences(html, model);
        renderSemanticPage(html, model, "appendix", "附录", "appendix");
        renderSemanticPage(html, model, "acknowledgements", "致谢", "acknowledgements");
        html.append("</main>");
        renderBackCover(html);
        return html.append("</body></html>").toString();
    }

    private void renderFormalCover(StringBuilder html, PaperDocumentModel model) {
        String workName = "DESIGN".equalsIgnoreCase(model.paper().workType()) ? "本科毕业设计" : "本科毕业论文";
        html.append("<section class=\"cover-page formal-cover\"><img class=\"swufe-logo\" src=\"")
                .append(assetData("thesis/swufe-logo.jpeg", "image/jpeg")).append("\" alt=\"西南财经大学\"/>")
                .append("<div class=\"formal-cover-type\">").append(workName).append("</div>")
                .append("<h1>").append(text(model.paper().title())).append("</h1><dl>");
        coverField(html, "论文题目", model.paper().title());
        coverField(html, "所在学院", model.paper().collegeName());
        coverField(html, "专业", model.paper().majorName());
        coverField(html, "学生姓名", model.paper().studentName());
        coverField(html, "学号", model.paper().studentNumber());
        coverField(html, "年级", model.paper().gradeName());
        coverField(html, "指导教师", model.paper().teacherName());
        html.append("</dl><div class=\"cover-date\">")
                .append(model.paper().completionYear() == null ? "____" : model.paper().completionYear())
                .append("年 ")
                .append(model.paper().completionMonth() == null ? "__" : model.paper().completionMonth())
                .append("月</div></section>");
    }

    private void coverField(StringBuilder html, String label, String value) {
        html.append("<dt>").append(label).append("</dt><dd>").append(text(value)).append("</dd>");
    }

    private void renderOriginality(StringBuilder html, PaperDocumentModel model) {
        html.append("<section class=\"originality-page\"><h1>西南财经大学<br/>本科毕业论文原创性及知识产权声明</h1>")
                .append("<p>本人郑重声明：所呈交的毕业论文是本人在导师的指导下取得的成果，论文写作严格遵循学术规范。对本论文的研究做出重要贡献的个人和集体，均已在文中以明确方式标明。因本毕业论文引起的法律结果完全由本人承担。</p>")
                .append("<p>本毕业论文成果归西南财经大学所有。</p><p>特此声明</p>")
                .append("<div class=\"signature\">毕业论文作者签名：（必须手写）<br/>作者专业：（手写）<br/>作者学号：（手写）<br/>____年__月__日</div></section>");
    }

    private void renderSemanticPage(StringBuilder html, PaperDocumentModel model, String key, String title, String classes) {
        PaperDocumentModel.ChapterItem chapter = findChapter(model, key);
        if (chapter == null) return;
        html.append("<section class=\"semantic-page ").append(classes).append("\" data-section-key=\"")
                .append(key).append("\"><h1 class=\"special-title\">").append(title).append("</h1>");
        for (JsonNode node : chapter.content().path("content")) renderNode(html, node, model);
        html.append("</section>");
    }

    private void renderAbstractPage(StringBuilder html, PaperDocumentModel model, String abstractKey,
                                    String keywordsKey, String title, String keywordsLabel, boolean english) {
        PaperDocumentModel.ChapterItem abstractChapter = findChapter(model, abstractKey);
        PaperDocumentModel.ChapterItem keywordsChapter = findChapter(model, keywordsKey);
        if (abstractChapter == null && keywordsChapter == null) return;
        html.append("<section class=\"semantic-page front-page abstract-page")
                .append(english ? " english" : "").append("\" data-section-key=\"").append(abstractKey)
                .append("\"><h1 class=\"special-title\">").append(title).append("</h1>");
        if (abstractChapter != null) {
            for (JsonNode node : abstractChapter.content().path("content")) renderNode(html, node, model);
        }
        if (keywordsChapter != null) {
            html.append("<div class=\"keywords\"><strong>").append(keywordsLabel).append("：</strong>");
            for (JsonNode block : keywordsChapter.content().path("content")) {
                if ("paragraph".equals(block.path("type").asText())) {
                    for (JsonNode inline : block.path("content")) renderNode(html, inline, model);
                } else {
                    renderNode(html, block, model);
                }
            }
            html.append("</div>");
        }
        html.append("</section>");
    }

    private void renderToc(StringBuilder html, PaperDocumentModel model) {
        html.append("<section class=\"toc-page\" data-section-key=\"toc\"><h1 class=\"special-title\">目录</h1><ol>");
        for (PaperDocumentModel.ChapterItem chapter : bodyChapters(model)) {
            html.append("<li class=\"toc-level-").append(chapter.level()).append("\"><a href=\"#chapter-")
                    .append(chapter.id()).append("\"><span>").append(text(chapter.title()))
                    .append("</span></a></li>");
        }
        html.append("<li><a href=\"#references\"><span>参考文献</span></a></li></ol></section>");
    }

    private void renderChapter(StringBuilder html, PaperDocumentModel.ChapterItem chapter, PaperDocumentModel model) {
        int level = Math.min(3, Math.max(1, chapter.level() - 1));
        html.append("<section id=\"chapter-").append(chapter.id()).append("\" class=\"chapter level-")
                .append(level).append("\" data-chapter-id=\"").append(chapter.id()).append("\"><h")
                .append(level).append(" class=\"chapter-title\">").append(text(chapter.title())).append("</h")
                .append(level).append('>');
        for (JsonNode node : chapter.content().path("content")) renderNode(html, node, model);
        html.append("</section>");
    }

    private List<PaperDocumentModel.ChapterItem> bodyChapters(PaperDocumentModel model) {
        PaperDocumentModel.ChapterItem body = findChapter(model, "body");
        if (body == null) return model.chapters().stream().filter(this::ordinaryChapter).toList();
        return model.chapters().stream().filter(chapter -> isDescendantOf(chapter, body.id(), model.chapters())).toList();
    }

    private boolean isDescendantOf(PaperDocumentModel.ChapterItem chapter, Long ancestor,
                                   List<PaperDocumentModel.ChapterItem> chapters) {
        Long parent = chapter.parentId();
        while (parent != null) {
            if (parent.equals(ancestor)) return true;
            Long current = parent;
            parent = chapters.stream().filter(item -> item.id().equals(current))
                    .map(PaperDocumentModel.ChapterItem::parentId).findFirst().orElse(null);
        }
        return false;
    }

    private boolean ordinaryChapter(PaperDocumentModel.ChapterItem chapter) {
        String key = chapter.sectionKey();
        return key == null || (!List.of("cover", "originality", "abstract_zh", "keywords_zh", "abstract_en",
                "keywords_en", "toc", "body", "references", "appendix", "acknowledgements", "back_cover").contains(key));
    }

    private PaperDocumentModel.ChapterItem findChapter(PaperDocumentModel model, String key) {
        return model.chapters().stream().filter(chapter -> key.equals(chapter.sectionKey())).findFirst().orElse(null);
    }

    private void renderBackCover(StringBuilder html) {
        html.append("<section class=\"back-cover\"><img src=\"")
                .append(assetData("thesis/swufe-back-cover.png", "image/png"))
                .append("\" alt=\"光华铁树\"/></section>");
    }

    private String assetData(String resource, String mime) {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            if (input == null) return "";
            return "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(input.readAllBytes());
        } catch (Exception ignored) {
            return "";
        }
    }

    private String grayscaleAssetData(String resource) {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) throw new BizException(500, "课程论文校徽资源不存在");
            BufferedImage source = ImageIO.read(input);
            if (source == null) throw new BizException(500, "课程论文校徽资源损坏");
            BufferedImage grayscale = new BufferedImage(
                    source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < source.getHeight(); y++) {
                for (int x = 0; x < source.getWidth(); x++) {
                    int rgb = source.getRGB(x, y);
                    int red = (rgb >> 16) & 0xff;
                    int green = (rgb >> 8) & 0xff;
                    int blue = rgb & 0xff;
                    int luminance = (299 * red + 587 * green + 114 * blue + 500) / 1000;
                    int watermark = Math.min(255, (33 * luminance + 67 * 255 + 50) / 100);
                    grayscale.setRGB(x, y, (watermark << 16) | (watermark << 8) | watermark);
                }
            }
            if (!ImageIO.write(grayscale, "png", output)) {
                throw new BizException(500, "课程论文校徽转换失败");
            }
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(output.toByteArray());
        } catch (BizException exception) {
            throw exception;
        } catch (Exception ignored) {
            throw new BizException(500, "课程论文校徽读取失败");
        }
    }

    private void renderHeader(StringBuilder html, TemplateFormat format) {
        if (format.header().enabled()) {
            html.append("<header class=\"running-header align-").append(attr(format.header().alignment())).append("\">")
                    .append(text(format.header().text())).append("</header>");
        }
    }

    private void renderCover(StringBuilder html, PaperDocumentModel model) {
        html.append("<section class=\"cover-page\"><div class=\"cover-type\">")
                .append(switch (model.paper().paperType()) {
                    case course -> "课程论文";
                    case project -> "项目论文";
                    default -> "毕业论文";
                })
                .append("</div><h1>").append(text(model.paper().title())).append("</h1>")
                .append("<dl><dt>学院</dt><dd>").append(text(model.paper().collegeName())).append("</dd>")
                .append("<dt>学生</dt><dd>").append(text(model.paper().studentName())).append("</dd>");
        if (!model.paper().teacherName().isBlank()) {
            html.append("<dt>指导教师</dt><dd>").append(text(model.paper().teacherName())).append("</dd>");
        }
        html.append("</dl></section>");
    }

    private void renderNode(StringBuilder html, JsonNode node, PaperDocumentModel model) {
        switch (node.path("type").asText()) {
            case "paragraph" -> renderTextBlock(html, node, "p", model);
            case "heading" -> renderTextBlock(html, node, "h" + Math.min(3, Math.max(1,
                    node.path("attrs").path("level").asInt(1))), model);
            case "image" -> renderImage(html, node);
            case "table" -> renderTable(html, node, model);
            case "hardBreak" -> html.append("<br/>");
            case "citation" -> renderCitation(html, node, model);
            case "text" -> renderText(html, node);
            default -> {
                for (JsonNode child : node.path("content")) renderNode(html, child, model);
            }
        }
    }

    private void renderCourseNode(StringBuilder html, JsonNode node, PaperDocumentModel model) {
        String type = node.path("type").asText();
        if ("bulletList".equals(type) || "orderedList".equals(type)) {
            renderList(html, node, model);
        } else {
            renderNode(html, node, model);
        }
    }

    private void renderList(StringBuilder html, JsonNode node, PaperDocumentModel model) {
        boolean ordered = "orderedList".equals(node.path("type").asText());
        String tag = ordered ? "ol" : "ul";
        html.append('<').append(tag);
        int start = node.path("attrs").path("start").asInt(1);
        if (ordered && start != 1) html.append(" start=\"").append(start).append("\"");
        html.append('>');
        for (JsonNode item : node.path("content")) {
            if (!"listItem".equals(item.path("type").asText())) continue;
            html.append("<li>");
            for (JsonNode child : item.path("content")) renderCourseNode(html, child, model);
            html.append("</li>");
        }
        html.append("</").append(tag).append('>');
    }

    private void renderTextBlock(StringBuilder html, JsonNode node, String tag, PaperDocumentModel model) {
        JsonNode attrs = node.path("attrs");
        String alignment = attrs.path("textAlign").isTextual() ? attrs.path("textAlign").asText() : "";
        double indent = attrs.path("firstLineIndent").asDouble(0);
        html.append('<').append(tag);
        List<String> rules = new ArrayList<>();
        if (!alignment.isBlank()) rules.add("text-align:" + alignment);
        if (indent > 0) rules.add("text-indent:" + number(indent) + "em");
        if (!rules.isEmpty()) html.append(" style=\"").append(String.join(";", rules)).append("\"");
        html.append('>');
        for (JsonNode child : node.path("content")) renderNode(html, child, model);
        html.append("</").append(tag).append('>');
    }

    private void renderText(StringBuilder html, JsonNode node) {
        boolean bold = false;
        boolean italic = false;
        for (JsonNode mark : node.path("marks")) {
            bold |= "bold".equals(mark.path("type").asText());
            italic |= "italic".equals(mark.path("type").asText());
        }
        if (bold) html.append("<strong>");
        if (italic) html.append("<em>");
        html.append(text(node.path("text").asText()));
        if (italic) html.append("</em>");
        if (bold) html.append("</strong>");
    }

    private void renderCitation(StringBuilder html, JsonNode node, PaperDocumentModel model) {
        long referenceId = node.path("attrs").path("referenceId").asLong();
        Integer number = model.referenceNumbers().get(referenceId);
        html.append("<span data-reference-id=\"").append(referenceId).append("\" class=\"citation\">[")
                .append(number == null ? "?" : number).append("]</span>");
    }

    private void renderImage(StringBuilder html, JsonNode node) {
        JsonNode attrs = node.path("attrs");
        long id = attrs.path("resourceId").asLong();
        int width = attrs.path("widthPercent").asInt(70);
        String alignment = attrs.path("alignment").asText("center");
        String caption = attrs.path("caption").asText("");
        html.append("<figure class=\"paper-image align-").append(attr(alignment))
                .append("\" data-resource-id=\"").append(id).append("\" style=\"width:").append(width).append("%\">")
                .append("<img src=\"paper-resource:").append(id).append("\" alt=\"")
                .append(attr(caption.isBlank() ? "论文图片" : caption)).append("\"/>");
        if (!caption.isBlank()) html.append("<figcaption>").append(text(caption)).append("</figcaption>");
        html.append("</figure>");
    }

    private void renderTable(StringBuilder html, JsonNode node, PaperDocumentModel model) {
        String style = node.path("attrs").path("tableStyle").asText("grid");
        String caption = node.path("attrs").path("caption").asText("");
        html.append("<table class=\"academic-table ").append("three-line".equals(style) ? "three-line" : "grid").append("\">");
        if (!caption.isBlank()) html.append("<caption>").append(text(caption)).append("</caption>");
        html.append("<tbody>");
        for (JsonNode row : node.path("content")) {
            html.append("<tr>");
            for (JsonNode cell : row.path("content")) {
                String tag = "tableHeader".equals(cell.path("type").asText()) ? "th" : "td";
                html.append('<').append(tag);
                int colspan = cell.path("attrs").path("colspan").asInt(1);
                int rowspan = cell.path("attrs").path("rowspan").asInt(1);
                if (colspan > 1) html.append(" colspan=\"").append(colspan).append("\"");
                if (rowspan > 1) html.append(" rowspan=\"").append(rowspan).append("\"");
                html.append('>');
                for (JsonNode child : cell.path("content")) renderNode(html, child, model);
                html.append("</").append(tag).append('>');
            }
            html.append("</tr>");
        }
        html.append("</tbody></table>");
    }

    private void renderReferences(StringBuilder html, PaperDocumentModel model) {
        if (model.references().isEmpty()) return;
        html.append("<section id=\"references\" class=\"references\"><h1>参考文献</h1><ol>");
        for (PaperDocumentModel.ReferenceItem reference : model.references()) {
            Integer number = model.referenceNumbers().get(reference.id());
            html.append("<li value=\"").append(number).append("\">[").append(number).append("] ")
                    .append(text(formatReference(reference))).append("</li>");
        }
        html.append("</ol></section>");
    }

    private String formatReference(PaperDocumentModel.ReferenceItem reference) {
        if (reference.formatted() != null && !reference.formatted().isBlank()) return reference.formatted();
        StringBuilder value = new StringBuilder().append(reference.authors()).append(". ").append(reference.title());
        if (reference.source() != null && !reference.source().isBlank()) value.append("[J]. ").append(reference.source());
        if (reference.publicationYear() != null) value.append(", ").append(reference.publicationYear());
        if (reference.volume() != null && !reference.volume().isBlank()) value.append(", ").append(reference.volume());
        if (reference.issueNo() != null && !reference.issueNo().isBlank()) value.append('(').append(reference.issueNo()).append(')');
        if (reference.pages() != null && !reference.pages().isBlank()) value.append(": ").append(reference.pages());
        if (reference.doi() != null && !reference.doi().isBlank()) value.append(". DOI: ").append(reference.doi());
        return value.append('.').toString();
    }

    private void renderFooter(StringBuilder html, TemplateFormat format) {
        if (!format.footer().enabled()) return;
        html.append("<footer class=\"running-footer align-").append(attr(format.footer().alignment())).append("\">")
                .append(text(format.footer().text()));
        if (format.footer().pageNumber().enabled()) html.append("<span class=\"page-number\"></span>");
        html.append("</footer>");
    }

    private String styles(TemplateFormat format) {
        TemplateFormat.Margins margin = format.page().margins();
        TemplateFormat.ParagraphStyle body = format.body();
        String pageMargin = number(margin.topMm()) + "mm " + number(margin.rightMm()) + "mm "
                + number(margin.bottomMm()) + "mm " + number(margin.leftMm()) + "mm";
        return "@page{size:A4;margin:" + pageMargin
                + ";@top-center{content:element(header)}@bottom-center{content:element(footer)}}"
                + "@page numbered{size:A4;margin:" + pageMargin + ";@bottom-center{content:counter(page);font-size:9pt}}"
                + "@page unnumbered{size:A4;margin:" + pageMargin + ";@bottom-center{content:none}}"
                + "*{box-sizing:border-box}body{margin:0;color:#111;font-family:'" + css(body.fontFamilyZh()) + "','"
                + css(body.fontFamilyEn()) + "','PaperLatin','PaperCJK',serif;font-size:" + number(body.fontSizePt()) + "pt;line-height:"
                + number(body.lineSpacing()) + ";text-align:" + body.alignment() + "}"
                + ".cover-page{min-height:240mm;page-break-after:always;text-align:center;padding-top:35mm}.cover-type{font-size:22pt;letter-spacing:.35em}.cover-page h1{margin:55mm 0 35mm;font-size:24pt}.cover-page dl{width:110mm;margin:auto;text-align:left}.cover-page dt{float:left;clear:left;width:35%;padding:2.5mm;text-align:right}.cover-page dd{margin-left:35%;padding:2.5mm;border-bottom:1px solid #333}"
                + headingCss("h1,.references>h1,.special-title", format.headings().h1())
                + headingCss("h2", format.headings().h2()) + headingCss("h3", format.headings().h3())
                + ".paper-body p,.semantic-page p,.originality-page p{margin:0 0 " + number(body.spaceAfterPt()) + "pt;text-indent:" + number(body.firstLineIndentChars()) + "em}.chapter-title{page-break-after:avoid}.chapter{page-break-inside:auto}.paper-image{margin:5mm auto;text-align:center}.paper-image.align-left{margin-left:0}.paper-image.align-right{margin-right:0}.paper-image img{display:block;width:100%;height:auto}.paper-image figcaption,.academic-table caption{margin:5.25pt 0;font:700 10.5pt 黑体,'PaperCJK',sans-serif;text-align:center}"
                + ".academic-table{width:100%;margin:5mm 0;border-collapse:collapse;page-break-inside:avoid;font-size:10.5pt;line-height:1}.academic-table.grid th,.academic-table.grid td{border:1px solid #222}.academic-table th,.academic-table td{padding:2mm}.academic-table.three-line{border-top:2px solid;border-bottom:2px solid}.academic-table.three-line th{border-bottom:1px solid}.citation{white-space:nowrap}.references ol{padding-left:2em}.references li{padding-left:.4em;margin-bottom:2mm}.running-header,.running-footer{position:running(header);font-size:9pt}.running-footer{position:running(footer)}.align-center{text-align:center}.align-right{text-align:right}.align-left{text-align:left}.page-number:after{content:counter(page)}"
                + ".formal-cover{padding-top:8mm;min-height:225mm}.swufe-logo{width:125mm;max-height:24mm}.formal-cover-type{margin-top:18mm;font:700 36pt 华文中宋,'PaperCJK',serif;letter-spacing:.1em}.formal-cover h1{margin:14mm 0 10mm;font:700 22pt 华文中宋,'PaperCJK',serif}.formal-cover dl{font:700 16pt 华文仿宋,'PaperCJK',serif}.formal-cover dt{width:30%;padding:1.5mm}.formal-cover dd{margin-left:30%;min-height:7mm;padding:1.5mm}.cover-date{margin-top:8mm;font:700 16pt 华文仿宋,'PaperCJK',serif}.originality-page,.front-page,.toc-page{page-break-after:always;min-height:225mm}.semantic-page{min-height:0}.appendix,.acknowledgements{page-break-before:always;page-break-after:always;min-height:220mm}.originality-page h1{text-align:center;font:700 18pt 华文中宋,'PaperCJK',serif;line-height:1.5;margin:20mm 0}.signature{text-align:left;margin:30mm 0 0 65mm;line-height:2}.formal-cover,.originality-page,.back-cover{page:unnumbered}.front-page,.toc-page,.body-pages{page:numbered}.abstract-page,.body-pages{-fs-page-sequence:start}.toc-page ol{list-style:none;padding:0}.toc-page li{margin:3mm 0}.toc-page a{color:#111;text-decoration:none}.toc-page a:after{content:leader('.') target-counter(attr(href),page)}.toc-level-2{padding-left:2em}.toc-level-3{padding-left:4em}.back-cover{page-break-before:always;min-height:220mm;position:relative}.back-cover img{position:absolute;width:150mm;max-height:210mm;left:0;bottom:0}";
    }

    private String courseStyles() {
        return "@page{size:A4;margin:20mm 31.7mm 4.3mm 31.7mm}"
                + "*{box-sizing:border-box}"
                + "body.course-paper{margin:0;color:#111;font-family:'STSONG','宋体','PaperCJK','times',serif;font-size:12pt;line-height:18pt;text-align:justify}"
                + ".course-cover{position:relative;page-break-after:always;text-align:center;padding-top:8mm;overflow:hidden}"
                + ".course-logo{position:absolute;width:70mm;height:auto;left:38.3mm;top:42mm;z-index:0}"
                + ".course-cover-content{position:relative;z-index:1}"
                + ".course-school-cn{font-family:'STXINWEI','华文新魏','PaperCJK',serif;font-size:36pt;line-height:1.2;margin:0}"
                + ".course-school-en{font-family:'BRUSHSCI','Brush Script MT','times','PaperLatin',cursive;font-size:22pt;line-height:1.2;margin:2pt 0 18pt}"
                + ".course-report-name{font-family:'simhei','黑体','PaperCJK',sans-serif;font-size:36pt;font-weight:700;line-height:1.2;margin:8pt 0 20pt}"
                + ".course-cover-fields{width:125mm;margin:0 auto;font-family:'STFANGSO','华文仿宋','PaperCJK',serif;font-size:16pt;font-weight:700;line-height:24pt;text-align:left}"
                + ".course-cover-fields:after{content:'';display:block;clear:both}"
                + ".course-cover-fields dt{float:left;clear:left;width:36mm;padding:3pt 4pt;text-align:right}"
                + ".course-cover-fields dd{margin:0 0 0 36mm;padding:3pt 6pt;border-bottom:1pt solid #111;min-height:24pt}"
                + ".course-review-box{position:relative;height:103mm;margin:6pt auto 0;padding:6pt 8pt;border:1pt solid #111;font-family:'STSONG','宋体','PaperCJK',serif;font-size:12pt;line-height:18pt;text-align:left}"
                + ".course-review-comment{display:block}"
                + ".course-review-space{height:70mm}"
                + ".course-review-score{display:block;margin-left:40mm;font-weight:700}"
                + ".course-review-signature{display:inline-block;margin-left:39mm;width:55mm;font-weight:700}"
                + ".course-review-date{display:inline-block}"
                + ".course-report-summary{page-break-inside:avoid}"
                + ".course-report-label{font-family:'STSONG','宋体','PaperCJK',serif;font-size:16pt;font-weight:700;line-height:24pt;text-align:center;margin:6pt 0;text-indent:0}"
                + ".course-summary-table{width:100%;border-collapse:collapse;margin:0 0 6pt;font-family:'STSONG','宋体','PaperCJK',serif;font-size:12pt;line-height:18pt}"
                + ".course-summary-table th,.course-summary-table td{border:1pt solid #111;padding:4pt}"
                + ".course-summary-table th{width:32%;font-weight:700;text-align:center}"
                + ".course-summary-table p,.course-summary-table h1,.course-summary-table h2,.course-summary-table h3{margin:0;text-indent:0}"
                + ".course-content p{margin:4pt 0;text-indent:0}"
                + ".course-content h1{font-family:'STSONG','宋体','PaperCJK',serif;font-size:16pt;font-weight:700;line-height:24pt;margin:6pt 0;text-indent:0}"
                + ".course-content h2{font-family:'STSONG','宋体','PaperCJK',serif;font-size:14pt;font-weight:700;line-height:21pt;margin:10pt 0 4pt;text-indent:0}"
                + ".course-content h3{font-family:'STSONG','宋体','PaperCJK',serif;font-size:12pt;font-weight:700;line-height:1;margin:4pt 0 2pt;text-indent:0}"
                + ".course-section{page-break-inside:auto}.course-section>h1{page-break-after:avoid}"
                + ".course-content ul,.course-content ol{margin:2pt 0;padding-left:42.5pt}"
                + ".course-content li{margin:2pt 0;text-indent:-18pt}"
                + ".course-content li>p{margin:2pt 0;text-indent:0}"
                + ".course-content li>p:first-child{display:inline}"
                + ".course-content .paper-image{margin:4pt auto 0;text-align:center}"
                + ".course-content .paper-image.align-left{margin-left:0}.course-content .paper-image.align-right{margin-right:0}"
                + ".course-content .paper-image img{display:block;width:100%;height:auto}"
                + ".course-content figcaption,.course-content .academic-table caption{font-family:'STSONG','宋体','PaperCJK',serif;font-size:10.5pt;font-style:italic;font-weight:400;text-align:center;margin:2pt 0 12pt}"
                + ".course-content .academic-table{width:100%;margin:6pt 0 12pt;border:0;border-collapse:collapse;page-break-inside:avoid;font-size:10pt;line-height:15pt}"
                + ".course-content .academic-table th,.course-content .academic-table td{border:0;padding:3pt}"
                + ".course-content .academic-table th{background:#D9E2F3;font-weight:700}"
                + ".course-content .citation{white-space:nowrap}.course-references{page-break-inside:auto}";
    }

    private String headingCss(String selector, TemplateFormat.ParagraphStyle style) {
        return selector + "{font-family:'" + css(style.fontFamilyZh()) + "','" + css(style.fontFamilyEn())
                + "','PaperLatin','PaperCJK',serif;font-size:" + number(style.fontSizePt()) + "pt;font-weight:"
                + (style.bold() ? "700" : "400") + ";text-align:" + style.alignment() + ";line-height:"
                + number(style.lineSpacing()) + ";margin:" + number(style.spaceBeforePt()) + "pt 0 "
                + number(style.spaceAfterPt()) + "pt;text-indent:0}";
    }

    private static String text(String value) {
        return HtmlUtils.htmlEscape(value == null ? "" : value, "UTF-8");
    }

    private static String attr(String value) {
        return text(value).replace("\"", "&quot;");
    }

    private static String css(String value) {
        return (value == null ? "" : value).replace("\\", "").replace("'", "");
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.2f", value).replaceAll("\\.?0+$", "");
    }
}

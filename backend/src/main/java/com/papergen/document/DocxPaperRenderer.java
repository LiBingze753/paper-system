package com.papergen.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.papergen.common.BizException;
import org.apache.poi.util.Units;
import org.apache.poi.xwpf.model.XWPFHeaderFooterPolicy;
import org.apache.poi.xwpf.usermodel.BreakType;
import org.apache.poi.xwpf.usermodel.LineSpacingRule;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.TableRowAlign;
import org.apache.poi.xwpf.usermodel.UnderlinePatterns;
import org.apache.poi.xwpf.usermodel.XWPFAbstractNum;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFFooter;
import org.apache.poi.xwpf.usermodel.XWPFHeader;
import org.apache.poi.xwpf.usermodel.XWPFNumbering;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFStyle;
import org.apache.poi.xwpf.usermodel.XWPFStyles;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTable.XWPFBorderType;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTBody;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTAbstractNum;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTR;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTStyle;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STFldCharType;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STJc;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STLineSpacingRule;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STNumberFormat;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STStyleType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Component
public class DocxPaperRenderer {
    static final BigInteger A4_WIDTH_TWIPS = BigInteger.valueOf(11906);
    static final BigInteger A4_HEIGHT_TWIPS = BigInteger.valueOf(16838);
    private static final String COURSE_COVER_RESOURCE = "thesis/swufe-course-cover.docx";
    private static final String COURSE_FONT = "宋体";

    private final Path storageDirectory;

    public DocxPaperRenderer(@Value("${PAPER_STORAGE_DIR:./storage}") String storageDirectory) {
        this.storageDirectory = Path.of(storageDirectory).toAbsolutePath().normalize();
    }

    public byte[] render(PaperDocumentModel model) {
        try (XWPFDocument document = createDocument(model);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            RenderContext context = new RenderContext(model);
            if (isFormalCourse(model)) {
                configureCourseStyles(document);
                replaceCourseCoverTokens(document, model);
                renderFormalCourse(document, model, context);
                cleanCoreProperties(document);
            } else if (model.paper().paperType() == com.papergen.domain.PaperType.graduation) {
                configurePage(document, model.format());
                configureStyles(document, model.format());
                renderGraduation(document, model, context);
            } else {
                configurePage(document, model.format());
                configureStyles(document, model.format());
                configureHeaderFooter(document, model.format());
                renderCover(document, model);
                for (PaperDocumentModel.ChapterItem chapter : model.chapters()) {
                    renderChapter(document, chapter, context);
                }
                renderReferences(document, model);
            }
            document.write(output);
            return output.toByteArray();
        } catch (BizException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BizException(500, "DOCX 导出失败");
        }
    }

    private XWPFDocument createDocument(PaperDocumentModel model) throws Exception {
        if (!isFormalCourse(model)) return new XWPFDocument();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(COURSE_COVER_RESOURCE)) {
            if (input == null) throw new BizException(500, "课程设计报告封面模板不存在");
            return new XWPFDocument(input);
        }
    }

    private boolean isFormalCourse(PaperDocumentModel model) {
        return model.paper().paperType() == com.papergen.domain.PaperType.course
                && CoursePaperComplianceValidator.FORMAL_TEMPLATE_VERSION.equals(model.template().version());
    }

    private void configurePage(XWPFDocument document, TemplateFormat format) {
        CTBody body = document.getDocument().getBody();
        CTSectPr section = body.isSetSectPr() ? body.getSectPr() : body.addNewSectPr();
        CTPageSz pageSize = section.isSetPgSz() ? section.getPgSz() : section.addNewPgSz();
        pageSize.setW(A4_WIDTH_TWIPS);
        pageSize.setH(A4_HEIGHT_TWIPS);
        TemplateFormat.Margins source = format.page().margins();
        CTPageMar margins = section.isSetPgMar() ? section.getPgMar() : section.addNewPgMar();
        margins.setTop(twips(source.topMm()));
        margins.setBottom(twips(source.bottomMm()));
        margins.setLeft(twips(source.leftMm()));
        margins.setRight(twips(source.rightMm()));
        margins.setHeader(twips(format.page().headerDistanceMm()));
        margins.setFooter(twips(format.page().footerDistanceMm()));
        margins.setGutter(BigInteger.ZERO);
        document.getSettings().setMirrorMargins(true);
        if (format.page().differentFirstPage() && !section.isSetTitlePg()) section.addNewTitlePg();
        TemplateFormat.PageNumber number = format.footer().pageNumber();
        if (number.enabled()) {
            var pageNumber = section.isSetPgNumType() ? section.getPgNumType() : section.addNewPgNumType();
            pageNumber.setStart(BigInteger.valueOf(number.startAt()));
            pageNumber.setFmt(switch (number.format()) {
                case "roman-lower" -> STNumberFormat.LOWER_ROMAN;
                case "roman-upper" -> STNumberFormat.UPPER_ROMAN;
                default -> STNumberFormat.DECIMAL;
            });
        }
    }

    private void configureStyles(XWPFDocument document, TemplateFormat format) {
        XWPFStyles styles = document.getStyles() == null ? document.createStyles() : document.getStyles();
        addOrReplaceStyle(styles, createStyle("PaperTitle", "论文标题", format.headings().h1()));
        addOrReplaceStyle(styles, createStyle("PaperHeading1", "一级标题", format.headings().h1()));
        addOrReplaceStyle(styles, createStyle("PaperHeading2", "二级标题", format.headings().h2()));
        addOrReplaceStyle(styles, createStyle("PaperHeading3", "三级标题", format.headings().h3()));
        addOrReplaceStyle(styles, createStyle("PaperBody", "正文", format.body()));
        TemplateFormat.ReferenceStyle reference = format.references();
        addOrReplaceStyle(styles, createStyle("PaperReference", "参考文献正文",
                new TemplateFormat.ParagraphStyle(reference.fontFamilyZh(), reference.fontFamilyEn(),
                        reference.fontSizePt(), false, "left", reference.lineSpacing(), 0, 0, 0)));
    }

    private void configureCourseStyles(XWPFDocument document) {
        XWPFStyles styles = document.getStyles() == null ? document.createStyles() : document.getStyles();
        addOrReplaceStyle(styles, createCourseStyle(
                "PaperBody", "课程报告正文", 12, false, false, STJc.BOTH,
                360, STLineSpacingRule.EXACT, 80, 80, 0, 0));
        addOrReplaceStyle(styles, createCourseStyle(
                "PaperHeading1", "课程报告一级标题", 16, true, false, STJc.LEFT,
                480, STLineSpacingRule.EXACT, 120, 120, 0, 0));
        addOrReplaceStyle(styles, createCourseStyle(
                "PaperHeading2", "课程报告二级标题", 14, true, false, STJc.LEFT,
                420, STLineSpacingRule.EXACT, 200, 80, 0, 0));
        addOrReplaceStyle(styles, createCourseStyle(
                "PaperHeading3", "课程报告三级标题", 12, true, false, STJc.LEFT,
                240, STLineSpacingRule.AUTO, 80, 40, 0, 0));
        addOrReplaceStyle(styles, createCourseStyle(
                "PaperCaption", "课程报告图表题注", 10.5, false, true, STJc.CENTER,
                240, STLineSpacingRule.AUTO, 40, 240, 0, 0));
        addOrReplaceStyle(styles, createCourseStyle(
                "PaperReportLabel", "课程报告页面标签", 16, true, false, STJc.CENTER,
                480, STLineSpacingRule.EXACT, 120, 120, 0, 0));
        addOrReplaceStyle(styles, createCourseStyle(
                "PaperTableText", "课程报告表格正文", 10, false, false, STJc.LEFT,
                240, STLineSpacingRule.AUTO, 0, 0, 0, 0));
        addOrReplaceStyle(styles, createCourseStyle(
                "PaperBullet", "课程报告列表正文", 12, false, false, STJc.BOTH,
                360, STLineSpacingRule.EXACT, 40, 40, 850, 360));
        addOrReplaceStyle(styles, createCourseStyle(
                "PaperReference", "课程报告参考文献", 12, false, false, STJc.LEFT,
                360, STLineSpacingRule.EXACT, 80, 80, 0, 0));
    }

    private XWPFStyle createCourseStyle(
            String id,
            String name,
            double size,
            boolean bold,
            boolean italic,
            STJc.Enum alignment,
            int line,
            STLineSpacingRule.Enum lineRule,
            int before,
            int after,
            int left,
            int hanging) {
        CTStyle style = CTStyle.Factory.newInstance();
        style.setStyleId(id);
        style.setType(STStyleType.PARAGRAPH);
        style.addNewName().setVal(name);
        var paragraph = style.addNewPPr();
        paragraph.addNewJc().setVal(alignment);
        var spacing = paragraph.addNewSpacing();
        spacing.setLine(BigInteger.valueOf(line));
        spacing.setLineRule(lineRule);
        spacing.setBefore(BigInteger.valueOf(before));
        spacing.setAfter(BigInteger.valueOf(after));
        var indentation = paragraph.addNewInd();
        indentation.setLeft(BigInteger.valueOf(left));
        indentation.setFirstLine(BigInteger.ZERO);
        if (hanging > 0) indentation.setHanging(BigInteger.valueOf(hanging));
        var run = style.addNewRPr();
        setFonts(run, COURSE_FONT, COURSE_FONT);
        run.addNewSz().setVal(BigInteger.valueOf(Math.round(size * 2)));
        run.addNewSzCs().setVal(BigInteger.valueOf(Math.round(size * 2)));
        if (bold) {
            run.addNewB();
            run.addNewBCs();
        }
        if (italic) {
            run.addNewI();
            run.addNewICs();
        }
        return new XWPFStyle(style);
    }

    private void addOrReplaceStyle(XWPFStyles styles, XWPFStyle style) {
        XWPFStyle existing = styles.getStyle(style.getStyleId());
        if (existing == null) {
            styles.addStyle(style);
        } else {
            existing.setStyle(style.getCTStyle());
        }
    }

    private XWPFStyle createStyle(String id, String name, TemplateFormat.ParagraphStyle source) {
        CTStyle style = CTStyle.Factory.newInstance();
        style.setStyleId(id);
        style.setType(STStyleType.PARAGRAPH);
        style.addNewName().setVal(name);
        var paragraph = style.addNewPPr();
        paragraph.addNewJc().setVal(justification(source.alignment()));
        var spacing = paragraph.addNewSpacing();
        spacing.setBefore(points(source.spaceBeforePt()));
        spacing.setAfter(points(source.spaceAfterPt()));
        spacing.setLine(BigInteger.valueOf(Math.round(source.lineSpacing() * 240)));
        var run = style.addNewRPr();
        setFonts(run, source.fontFamilyZh(), source.fontFamilyEn());
        run.addNewSz().setVal(BigInteger.valueOf(Math.round(source.fontSizePt() * 2)));
        run.addNewSzCs().setVal(BigInteger.valueOf(Math.round(source.fontSizePt() * 2)));
        if (source.bold()) {
            run.addNewB();
            run.addNewBCs();
        }
        return new XWPFStyle(style);
    }

    private void replaceCourseCoverTokens(XWPFDocument document, PaperDocumentModel model) {
        PaperDocumentModel.PaperInfo paper = model.paper();
        Map<String, String> replacements = new LinkedHashMap<>();
        replacements.put("{{TITLE}}", normalizeCoverValue(paper.title()));
        replacements.put("{{COURSE_NAME}}", unwrapBookTitle(normalizeCoverValue(paper.courseName())));
        replacements.put("{{STUDENT_NUMBER}}", normalizeCoverValue(paper.studentNumber()));
        replacements.put("{{STUDENT_NAME}}", normalizeCoverValue(paper.studentName()));
        replacements.put("{{COLLEGE_NAME}}", normalizeCoverValue(paper.collegeName()));
        replacements.put("{{GRADE_NAME}}", normalizeCoverValue(paper.gradeName()));
        replacements.put("{{MAJOR_NAME}}", normalizeCoverValue(paper.majorName()));
        replacements.put("{{ACADEMIC_YEAR}}", normalizeCoverValue(paper.academicYear()));
        replacements.put("{{SEMESTER}}", normalizeCoverValue(paper.semester()));
        Map<String, Integer> counts = new HashMap<>();
        for (String token : replacements.keySet()) counts.put(token, 0);

        for (XWPFParagraph paragraph : document.getParagraphs()) {
            for (XWPFRun run : paragraph.getRuns()) {
                String text = run.getText(0);
                if (text == null) continue;
                for (Map.Entry<String, String> replacement : replacements.entrySet()) {
                    if (text.contains(replacement.getKey())) {
                        text = text.replace(replacement.getKey(), replacement.getValue());
                        counts.compute(replacement.getKey(), (key, count) -> count == null ? 1 : count + 1);
                    }
                }
                if (!text.equals(run.getText(0))) run.setText(text, 0);
            }
        }
        for (Map.Entry<String, Integer> count : counts.entrySet()) {
            if (count.getValue() != 1) {
                throw new BizException(500, "课程设计报告封面占位符异常");
            }
        }
    }

    private String normalizeCoverValue(String value) {
        return value == null ? "" : value.replaceAll("[\\r\\n\\t]+", " ").trim();
    }

    private String unwrapBookTitle(String value) {
        String unwrapped = value;
        while (unwrapped.length() >= 2 && unwrapped.startsWith("《") && unwrapped.endsWith("》")) {
            unwrapped = unwrapped.substring(1, unwrapped.length() - 1).trim();
        }
        return unwrapped;
    }

    private void renderFormalCourse(
            XWPFDocument document,
            PaperDocumentModel model,
            RenderContext context) throws Exception {
        XWPFParagraph summaryLabel = document.createParagraph();
        summaryLabel.setStyle("PaperReportLabel");
        summaryLabel.setAlignment(ParagraphAlignment.CENTER);
        summaryLabel.setPageBreak(true);
        summaryLabel.createRun().setText("报告摘要");

        XWPFTable summaryTable = document.createTable(4, 2);
        summaryTable.setTableAlignment(TableRowAlign.CENTER);
        summaryTable.setInsideHBorder(XWPFBorderType.SINGLE, 4, 0, "000000");
        summaryTable.setInsideVBorder(XWPFBorderType.SINGLE, 4, 0, "000000");
        summaryTable.setTopBorder(XWPFBorderType.SINGLE, 4, 0, "000000");
        summaryTable.setBottomBorder(XWPFBorderType.SINGLE, 4, 0, "000000");
        summaryTable.setLeftBorder(XWPFBorderType.SINGLE, 4, 0, "000000");
        summaryTable.setRightBorder(XWPFBorderType.SINGLE, 4, 0, "000000");
        renderCourseSummaryRow(summaryTable, 0, "主要模型方法",
                findChapter(model, "summary_methods"), context);
        renderCourseSummaryRow(summaryTable, 1, "模型的最佳性能",
                findChapter(model, "summary_best_performance"), context);
        renderCourseSummaryRow(summaryTable, 2, "报告总字数",
                findChapter(model, "summary_word_count"), context);
        renderCourseSummaryRow(summaryTable, 3, "代码行数",
                findChapter(model, "summary_code_lines"), context);

        XWPFParagraph bodyLabel = document.createParagraph();
        bodyLabel.setStyle("PaperReportLabel");
        bodyLabel.setAlignment(ParagraphAlignment.CENTER);
        bodyLabel.createRun().setText("报告正文");
        renderCourseBody(document, model, context);
        renderReferences(document, model);
    }

    private void renderCourseSummaryRow(
            XWPFTable table,
            int rowIndex,
            String label,
            PaperDocumentModel.ChapterItem chapter,
            RenderContext context) {
        XWPFTableCell labelCell = table.getRow(rowIndex).getCell(0);
        XWPFParagraph labelParagraph = labelCell.getParagraphs().get(0);
        labelParagraph.setStyle("PaperTableText");
        labelParagraph.setAlignment(ParagraphAlignment.CENTER);
        XWPFRun labelRun = labelParagraph.createRun();
        labelRun.setBold(true);
        labelRun.setText(label);

        XWPFTableCell valueCell = table.getRow(rowIndex).getCell(1);
        XWPFParagraph first = valueCell.getParagraphs().get(0);
        first.setStyle("PaperTableText");
        if (chapter == null || chapter.content() == null) return;
        boolean usedFirst = false;
        for (JsonNode block : chapter.content().path("content")) {
            if (!isCourseSummaryTextBlock(block)) {
                throw new BizException(422, "课程论文摘要仅支持文本内容");
            }
            XWPFParagraph paragraph = usedFirst ? valueCell.addParagraph() : first;
            usedFirst = true;
            renderParagraph(paragraph, block, context, "PaperTableText");
        }
    }

    private boolean isCourseSummaryTextBlock(JsonNode block) {
        String type = block.path("type").asText();
        if (!"paragraph".equals(type) && !"heading".equals(type)) return false;
        for (JsonNode inline : block.path("content")) {
            if (!Set.of("text", "citation", "hardBreak").contains(inline.path("type").asText())) {
                return false;
            }
        }
        return true;
    }

    private void renderCourseBody(
            XWPFDocument document,
            PaperDocumentModel model,
            RenderContext context) throws Exception {
        PaperDocumentModel.ChapterItem chapter = findChapter(model, "report_body");
        if (chapter == null || chapter.content() == null) return;
        for (JsonNode node : chapter.content().path("content")) renderBlock(document, node, context);
        for (PaperDocumentModel.ResourceItem resource : context.resourcesByChapter
                .getOrDefault(chapter.id(), List.of())) {
            if (context.renderedResources.add(resource.id())) renderImage(document, resource, null, context);
        }
    }

    private void cleanCoreProperties(XWPFDocument document) {
        var core = document.getProperties().getCoreProperties();
        core.setCategory("");
        core.setContentStatus("");
        core.setContentType("");
        core.setCreator("");
        core.setDescription("");
        core.setIdentifier("");
        core.setKeywords("");
        core.setLastModifiedByUser("");
        core.setSubjectProperty("");
        core.setTitle("");
        core.setVersion("");
        core.setRevision("");
        core.setCreated(Optional.empty());
        core.setModified(Optional.empty());
        core.setLastPrinted(Optional.empty());
        var extended = document.getProperties().getExtendedProperties().getUnderlyingProperties();
        extended.setApplication("PaperGen");
        extended.setPages(0);
        extended.setWords(0);
        extended.setCharacters(0);
        extended.setLines(0);
        extended.setParagraphs(0);
        extended.setTotalTime(0);
        extended.setCharactersWithSpaces(0);
    }

    private void configureHeaderFooter(XWPFDocument document, TemplateFormat format) {
        XWPFHeaderFooterPolicy policy = document.createHeaderFooterPolicy();
        if (format.header().enabled()) {
            XWPFHeader header = policy.createHeader(XWPFHeaderFooterPolicy.DEFAULT);
            XWPFParagraph paragraph = header.createParagraph();
            paragraph.setAlignment(alignment(format.header().alignment()));
            XWPFRun run = paragraph.createRun();
            configureRun(run, format.header().fontFamilyZh(), format.header().fontFamilyEn(),
                    format.header().fontSizePt(), false, false);
            run.setText(format.header().text());
        }
        if (format.footer().enabled()) {
            XWPFFooter footer = policy.createFooter(XWPFHeaderFooterPolicy.DEFAULT);
            XWPFParagraph paragraph = footer.createParagraph();
            paragraph.setAlignment(alignment(format.footer().pageNumber().enabled()
                    ? format.footer().pageNumber().alignment() : format.footer().alignment()));
            XWPFRun run = paragraph.createRun();
            configureRun(run, format.footer().fontFamilyZh(), format.footer().fontFamilyEn(),
                    format.footer().fontSizePt(), false, false);
            if (!format.footer().text().isBlank()) {
                run.setText(format.footer().text());
                if (format.footer().pageNumber().enabled()) run.setText("  ");
            }
            if (format.footer().pageNumber().enabled()) appendPageNumber(paragraph);
        }
    }

    private void appendPageNumber(XWPFParagraph paragraph) {
        CTR begin = paragraph.getCTP().addNewR();
        begin.addNewFldChar().setFldCharType(STFldCharType.BEGIN);
        CTR instruction = paragraph.getCTP().addNewR();
        instruction.addNewInstrText().setStringValue(" PAGE ");
        CTR separate = paragraph.getCTP().addNewR();
        separate.addNewFldChar().setFldCharType(STFldCharType.SEPARATE);
        separate.addNewT().setStringValue("1");
        CTR end = paragraph.getCTP().addNewR();
        end.addNewFldChar().setFldCharType(STFldCharType.END);
    }

    private void renderCover(XWPFDocument document, PaperDocumentModel model) {
        XWPFParagraph type = document.createParagraph();
        type.setAlignment(ParagraphAlignment.CENTER);
        type.setSpacingAfter(900);
        XWPFRun typeRun = type.createRun();
        typeRun.setBold(true);
        typeRun.setFontSize(22);
        typeRun.setText(switch (model.paper().paperType()) {
            case course -> "课程论文";
            case project -> "项目论文";
            default -> "毕业论文";
        });

        XWPFParagraph title = document.createParagraph();
        title.setStyle("PaperTitle");
        title.setAlignment(ParagraphAlignment.CENTER);
        title.setSpacingAfter(1200);
        title.createRun().setText(model.paper().title());
        addCoverLine(document, "学院：" + model.paper().collegeName());
        addCoverLine(document, "学生：" + model.paper().studentName());
        if (!model.paper().teacherName().isBlank()) addCoverLine(document, "指导教师：" + model.paper().teacherName());
        XWPFParagraph pageBreak = document.createParagraph();
        pageBreak.createRun().addBreak(BreakType.PAGE);
    }

    private void renderGraduation(XWPFDocument document, PaperDocumentModel model, RenderContext context)
            throws Exception {
        renderFormalCover(document, model);
        renderOriginality(document);
        sectionBreak(document, model.format(), false, 1);
        renderAbstractPage(document, findChapter(model, "abstract_zh"), findChapter(model, "keywords_zh"),
                "摘要", "关键词", context);
        sectionBreak(document, model.format(), true, 1);
        renderAbstractPage(document, findChapter(model, "abstract_en"), findChapter(model, "keywords_en"),
                "ABSTRACT", "KEY WORDS", context);
        pageBreak(document);
        renderToc(document);
        sectionBreak(document, model.format(), true, 1);
        PaperDocumentModel.ChapterItem body = findChapter(model, "body");
        for (PaperDocumentModel.ChapterItem chapter : model.chapters()) {
            if (body != null && isDescendantOf(chapter, body.id(), model.chapters())) {
                renderChapter(document, chapter, context);
            }
        }
        renderReferences(document, model);
        if (findChapter(model, "appendix") != null) {
            pageBreak(document);
            renderSemanticChapter(document, findChapter(model, "appendix"), "附录", context);
        }
        if (findChapter(model, "acknowledgements") != null) {
            pageBreak(document);
            renderSemanticChapter(document, findChapter(model, "acknowledgements"), "致谢", context);
        }
        sectionBreak(document, model.format(), true, 1);
        renderBackCover(document);
        document.getSettings().setUpdateFields();
    }

    private void renderFormalCover(XWPFDocument document, PaperDocumentModel model) throws Exception {
        XWPFParagraph logo = document.createParagraph();
        logo.setAlignment(ParagraphAlignment.CENTER);
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("thesis/swufe-logo.jpeg")) {
            if (input != null) logo.createRun().addPicture(input, XWPFDocument.PICTURE_TYPE_JPEG,
                    "swufe-logo.jpeg", Units.toEMU(480), Units.toEMU(85));
        }
        XWPFParagraph type = document.createParagraph();
        type.setAlignment(ParagraphAlignment.CENTER);
        type.setSpacingBefore(900);
        type.setSpacingAfter(900);
        XWPFRun typeRun = type.createRun();
        configureRun(typeRun, "华文中宋", "Times New Roman", 36, true, false);
        typeRun.setText("DESIGN".equalsIgnoreCase(model.paper().workType()) ? "本科毕业设计" : "本科毕业论文");
        XWPFParagraph title = document.createParagraph();
        title.setAlignment(ParagraphAlignment.CENTER);
        title.setSpacingAfter(600);
        XWPFRun titleRun = title.createRun();
        configureRun(titleRun, "华文中宋", "Times New Roman", 22, true, false);
        titleRun.setText(model.paper().title());
        formalCoverLine(document, "论文题目", model.paper().title());
        formalCoverLine(document, "所在学院", model.paper().collegeName());
        formalCoverLine(document, "专业", model.paper().majorName());
        formalCoverLine(document, "学生姓名", model.paper().studentName());
        formalCoverLine(document, "学号", model.paper().studentNumber());
        formalCoverLine(document, "年级", model.paper().gradeName());
        formalCoverLine(document, "指导教师", model.paper().teacherName());
        XWPFParagraph date = document.createParagraph();
        date.setAlignment(ParagraphAlignment.CENTER);
        date.setSpacingBefore(500);
        XWPFRun dateRun = date.createRun();
        configureRun(dateRun, "华文仿宋", "Times New Roman", 16, true, false);
        dateRun.setText((model.paper().completionYear() == null ? "____" : model.paper().completionYear())
                + "年 " + (model.paper().completionMonth() == null ? "__" : model.paper().completionMonth()) + "月");
        pageBreak(document);
    }

    private void formalCoverLine(XWPFDocument document, String label, String value) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setAlignment(ParagraphAlignment.CENTER);
        paragraph.setSpacingAfter(180);
        XWPFRun labelRun = paragraph.createRun();
        configureRun(labelRun, "华文仿宋", "Times New Roman", 16, true, false);
        labelRun.setText(label + "： ");
        XWPFRun valueRun = paragraph.createRun();
        configureRun(valueRun, "华文仿宋", "Times New Roman", 16, true, false);
        valueRun.setUnderline(UnderlinePatterns.SINGLE);
        valueRun.setText("  " + (value == null ? "" : value) + "                    ");
    }

    private void renderOriginality(XWPFDocument document) {
        XWPFParagraph heading = document.createParagraph();
        heading.setAlignment(ParagraphAlignment.CENTER);
        heading.setSpacingAfter(480);
        XWPFRun headingRun = heading.createRun();
        configureRun(headingRun, "华文中宋", "Times New Roman", 18, true, false);
        headingRun.setText("西南财经大学");
        headingRun.addBreak();
        headingRun.setText("本科毕业论文原创性及知识产权声明");
        declarationParagraph(document, "本人郑重声明：所呈交的毕业论文是本人在导师的指导下取得的成果，论文写作严格遵循学术规范。对本论文的研究做出重要贡献的个人和集体，均已在文中以明确方式标明。因本毕业论文引起的法律结果完全由本人承担。");
        declarationParagraph(document, "本毕业论文成果归西南财经大学所有。");
        declarationParagraph(document, "特此声明");
        XWPFParagraph signature = document.createParagraph();
        signature.setIndentationLeft(points(12 * 12).intValue());
        signature.setSpacingBefore(600);
        signature.createRun().setText("毕业论文作者签名：（必须手写）\n作者专业：（手写）\n作者学号：（手写）\n____年__月__日");
    }

    private void declarationParagraph(XWPFDocument document, String value) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setStyle("PaperBody");
        paragraph.setIndentationFirstLine(points(24).intValue());
        paragraph.createRun().setText(value);
    }

    private void renderSemanticChapter(XWPFDocument document, PaperDocumentModel.ChapterItem chapter,
                                       String title, RenderContext context) throws Exception {
        if (chapter == null) return;
        XWPFParagraph heading = document.createParagraph();
        heading.setStyle("PaperHeading1");
        heading.createRun().setText(title);
        for (JsonNode node : chapter.content().path("content")) renderBlock(document, node, context);
    }

    private void renderAbstractPage(XWPFDocument document,
                                    PaperDocumentModel.ChapterItem abstractChapter,
                                    PaperDocumentModel.ChapterItem keywordsChapter,
                                    String title,
                                    String keywordLabel,
                                    RenderContext context) throws Exception {
        if (abstractChapter == null && keywordsChapter == null) return;
        XWPFParagraph heading = document.createParagraph();
        heading.setStyle("PaperHeading1");
        heading.createRun().setText(title);
        if (abstractChapter != null) {
            for (JsonNode node : abstractChapter.content().path("content")) renderBlock(document, node, context);
        }
        if (keywordsChapter != null) {
            XWPFParagraph keyword = document.createParagraph();
            keyword.setStyle("PaperBody");
            XWPFRun label = keyword.createRun();
            label.setBold(true);
            label.setText(keywordLabel + "：");
            for (JsonNode node : keywordsChapter.content().path("content")) renderInline(keyword, node, context);
        }
    }

    private void renderToc(XWPFDocument document) {
        XWPFParagraph heading = document.createParagraph();
        heading.setStyle("PaperHeading1");
        heading.createRun().setText("目录");
        XWPFParagraph toc = document.createParagraph();
        CTR begin = toc.getCTP().addNewR();
        begin.addNewFldChar().setFldCharType(STFldCharType.BEGIN);
        toc.getCTP().addNewR().addNewInstrText().setStringValue(" TOC \\o \"1-3\" \\h \\z \\u ");
        CTR separate = toc.getCTP().addNewR();
        separate.addNewFldChar().setFldCharType(STFldCharType.SEPARATE);
        separate.addNewT().setStringValue("请在 Word 中更新目录");
        toc.getCTP().addNewR().addNewFldChar().setFldCharType(STFldCharType.END);
    }

    private void renderBackCover(XWPFDocument document) throws Exception {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setAlignment(ParagraphAlignment.CENTER);
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("thesis/swufe-back-cover.png")) {
            if (input != null) paragraph.createRun().addPicture(input, XWPFDocument.PICTURE_TYPE_PNG,
                    "swufe-back-cover.png", Units.toEMU(510), Units.toEMU(700));
        }
    }

    private void pageBreak(XWPFDocument document) {
        document.createParagraph().createRun().addBreak(BreakType.PAGE);
    }

    private void sectionBreak(XWPFDocument document, TemplateFormat format, boolean numbered, int startAt) {
        XWPFParagraph breakParagraph = document.createParagraph();
        CTSectPr section = breakParagraph.getCTP().addNewPPr().addNewSectPr();
        CTPageSz pageSize = section.addNewPgSz();
        pageSize.setW(A4_WIDTH_TWIPS);
        pageSize.setH(A4_HEIGHT_TWIPS);
        TemplateFormat.Margins source = format.page().margins();
        CTPageMar margins = section.addNewPgMar();
        margins.setTop(twips(source.topMm()));
        margins.setBottom(twips(source.bottomMm()));
        margins.setLeft(twips(source.leftMm()));
        margins.setRight(twips(source.rightMm()));
        margins.setHeader(twips(format.page().headerDistanceMm()));
        margins.setFooter(twips(format.page().footerDistanceMm()));
        margins.setGutter(BigInteger.ZERO);
        section.addNewType().setVal(org.openxmlformats.schemas.wordprocessingml.x2006.main.STSectionMark.NEXT_PAGE);
        if (numbered) {
            section.addNewPgNumType().setStart(BigInteger.valueOf(startAt));
            XWPFHeaderFooterPolicy policy = new XWPFHeaderFooterPolicy(document, section);
            XWPFFooter footer = policy.createFooter(XWPFHeaderFooterPolicy.DEFAULT);
            XWPFParagraph paragraph = footer.createParagraph();
            paragraph.setAlignment(ParagraphAlignment.CENTER);
            appendPageNumber(paragraph);
        }
    }

    private PaperDocumentModel.ChapterItem findChapter(PaperDocumentModel model, String key) {
        return model.chapters().stream().filter(chapter -> key.equals(chapter.sectionKey())).findFirst().orElse(null);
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

    private void addCoverLine(XWPFDocument document, String text) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setAlignment(ParagraphAlignment.CENTER);
        paragraph.setSpacingAfter(240);
        paragraph.createRun().setText(text);
    }

    private void renderChapter(XWPFDocument document, PaperDocumentModel.ChapterItem chapter, RenderContext context)
            throws Exception {
        XWPFParagraph heading = document.createParagraph();
        heading.setStyle(headingStyle(chapter.level()));
        heading.createRun().setText(chapter.title());
        for (JsonNode node : chapter.content().path("content")) renderBlock(document, node, context);
        for (PaperDocumentModel.ResourceItem resource : context.resourcesByChapter
                .getOrDefault(chapter.id(), List.of())) {
            if (context.renderedResources.add(resource.id())) renderImage(document, resource, null, context);
        }
    }

    private void renderBlock(XWPFDocument document, JsonNode node, RenderContext context) throws Exception {
        switch (node.path("type").asText()) {
            case "paragraph" -> renderParagraph(document.createParagraph(), node, context, "PaperBody");
            case "heading" -> renderParagraph(document.createParagraph(), node, context,
                    headingStyle(node.path("attrs").path("level").asInt(1)));
            case "bulletList", "orderedList" -> renderList(document, node, context, 0);
            case "image" -> renderImageNode(document, node, context);
            case "table" -> renderTable(document, node, context);
            case "hardBreak" -> document.createParagraph().createRun().addBreak();
            default -> {
                XWPFParagraph paragraph = document.createParagraph();
                paragraph.setStyle("PaperBody");
                renderInline(paragraph, node, context);
            }
        }
    }

    private void renderParagraph(XWPFParagraph paragraph, JsonNode node, RenderContext context, String style) {
        paragraph.setStyle(style);
        JsonNode attrs = node.path("attrs");
        if (context.formalCourse && "PaperBody".equals(style)) {
            paragraph.setAlignment(ParagraphAlignment.BOTH);
            paragraph.setIndentationFirstLine(0);
        } else {
            if (attrs.path("textAlign").isTextual()) {
                paragraph.setAlignment(alignment(attrs.path("textAlign").asText()));
            }
            double indent = attrs.path("firstLineIndent").asDouble(-1);
            if (indent >= 0) paragraph.setIndentationFirstLine(points(
                    indent * context.model.format().body().fontSizePt()).intValue());
            else if ("PaperBody".equals(style)) paragraph.setIndentationFirstLine(
                    points(context.model.format().body().firstLineIndentChars()
                            * context.model.format().body().fontSizePt()).intValue());
        }
        for (JsonNode child : node.path("content")) renderInline(paragraph, child, context);
    }

    private void renderInline(XWPFParagraph paragraph, JsonNode node, RenderContext context) {
        switch (node.path("type").asText()) {
            case "text" -> {
                XWPFRun run = paragraph.createRun();
                boolean bold = false;
                boolean italic = false;
                for (JsonNode mark : node.path("marks")) {
                    bold |= "bold".equals(mark.path("type").asText());
                    italic |= "italic".equals(mark.path("type").asText());
                }
                if (context.formalCourse) {
                    run.setBold(bold);
                    run.setItalic(italic);
                } else {
                    TemplateFormat.ParagraphStyle body = context.model.format().body();
                    configureRun(run, body.fontFamilyZh(), body.fontFamilyEn(), body.fontSizePt(), bold, italic);
                }
                run.setText(node.path("text").asText());
            }
            case "citation" -> {
                long referenceId = node.path("attrs").path("referenceId").asLong();
                Integer number = context.model.referenceNumbers().get(referenceId);
                paragraph.createRun().setText("[" + (number == null ? "?" : number) + "]");
            }
            case "hardBreak" -> paragraph.createRun().addBreak();
            default -> {
                for (JsonNode child : node.path("content")) renderInline(paragraph, child, context);
            }
        }
    }

    private void renderList(
            XWPFDocument document,
            JsonNode node,
            RenderContext context,
            int level) throws Exception {
        boolean ordered = "orderedList".equals(node.path("type").asText());
        int start = ordered ? node.path("attrs").path("start").asInt(1) : 1;
        BigInteger numId = createListNumbering(document, ordered, start, level);
        renderListItems(document, node, context, level, ordered, numId);
    }

    private void renderListItems(
            XWPFDocument document,
            JsonNode list,
            RenderContext context,
            int level,
            boolean ordered,
            BigInteger numId) throws Exception {
        for (JsonNode item : list.path("content")) {
            boolean numberedParagraphRendered = false;
            for (JsonNode block : item.path("content")) {
                String type = block.path("type").asText();
                if ("paragraph".equals(type) || "heading".equals(type)) {
                    XWPFParagraph paragraph = document.createParagraph();
                    renderParagraph(paragraph, block, context, "PaperBullet");
                    if (!numberedParagraphRendered) {
                        applyListFormatting(paragraph, numId, level);
                        numberedParagraphRendered = true;
                    }
                } else if ("bulletList".equals(type) || "orderedList".equals(type)) {
                    boolean nestedOrdered = "orderedList".equals(type);
                    int nestedLevel = Math.min(8, level + 1);
                    int nestedStart = nestedOrdered ? block.path("attrs").path("start").asInt(1) : 1;
                    BigInteger nestedNumId = createListNumbering(
                            document, nestedOrdered, nestedStart, nestedLevel);
                    renderListItems(document, block, context, nestedLevel,
                            nestedOrdered, nestedNumId);
                } else {
                    renderBlock(document, block, context);
                }
            }
            if (!numberedParagraphRendered) {
                XWPFParagraph paragraph = document.createParagraph();
                paragraph.setStyle("PaperBullet");
                applyListFormatting(paragraph, numId, level);
            }
        }
    }

    private void applyListFormatting(XWPFParagraph paragraph, BigInteger numId, int level) {
        int left = 850 + level * 360;
        paragraph.setStyle("PaperBullet");
        paragraph.setNumID(numId);
        paragraph.setNumILvl(BigInteger.valueOf(level));
        paragraph.setIndentationLeft(left);
        paragraph.setIndentationHanging(360);
        paragraph.setSpacingBefore(40);
        paragraph.setSpacingAfter(40);
        paragraph.setSpacingBetween(18, LineSpacingRule.EXACT);
    }

    private BigInteger createListNumbering(
            XWPFDocument document,
            boolean ordered,
            int start,
            int startLevel) {
        XWPFNumbering numbering = document.getNumbering() == null
                ? document.createNumbering()
                : document.getNumbering();
        BigInteger abstractId = BigInteger.valueOf(numbering.getAbstractNums().stream()
                .map(item -> item.getCTAbstractNum().getAbstractNumId().longValue())
                .max(Long::compareTo).orElse(0L) + 1);
        BigInteger numId = BigInteger.valueOf(numbering.getNums().stream()
                .map(item -> item.getCTNum().getNumId().longValue())
                .max(Long::compareTo).orElse(0L) + 1);
        CTAbstractNum abstractNum = CTAbstractNum.Factory.newInstance();
        abstractNum.setAbstractNumId(abstractId);
        for (int levelIndex = 0; levelIndex < 9; levelIndex++) {
            var level = abstractNum.addNewLvl();
            level.setIlvl(BigInteger.valueOf(levelIndex));
            level.addNewStart().setVal(BigInteger.valueOf(levelIndex == startLevel ? start : 1));
            level.addNewNumFmt().setVal(ordered ? STNumberFormat.DECIMAL : STNumberFormat.BULLET);
            level.addNewLvlText().setVal(ordered ? "%" + (levelIndex + 1) + "." : "•");
            level.addNewLvlJc().setVal(STJc.LEFT);
            var paragraph = level.addNewPPr();
            var indentation = paragraph.addNewInd();
            indentation.setLeft(BigInteger.valueOf(850L + levelIndex * 360L));
            indentation.setHanging(BigInteger.valueOf(360));
            var run = level.addNewRPr();
            setFonts(run, COURSE_FONT, COURSE_FONT);
        }
        numbering.addAbstractNum(new XWPFAbstractNum(abstractNum));
        numbering.addNum(abstractId, numId);
        return numId;
    }

    private void renderImageNode(XWPFDocument document, JsonNode node, RenderContext context) throws Exception {
        JsonNode attrs = node.path("attrs");
        long resourceId = attrs.path("resourceId").asLong();
        PaperDocumentModel.ResourceItem resource = context.resourcesById.get(resourceId);
        if (resource == null) throw new BizException(500, "论文图片资源不存在");
        context.renderedResources.add(resourceId);
        renderImage(document, resource, attrs, context);
    }

    private void renderImage(XWPFDocument document, PaperDocumentModel.ResourceItem resource,
                             JsonNode attrs, RenderContext context) throws Exception {
        Path path = resolveStoragePath(resource.storageKey());
        if (!Files.isRegularFile(path)) throw new BizException(500, "论文图片文件不存在");
        int widthPercent = attrs == null ? 70 : attrs.path("widthPercent").asInt(70);
        String imageAlignment = attrs == null ? "center" : attrs.path("alignment").asText("center");
        String caption = attrs == null ? resource.caption() : attrs.path("caption").asText(resource.caption());
        int maxWidth = (int) (printableWidthEmu(context.model.format()) * Math.max(10, Math.min(100, widthPercent)) / 100.0);
        int width = maxWidth;
        int height = (int) (maxWidth * 0.67);
        try (InputStream input = Files.newInputStream(path)) {
            BufferedImage image = ImageIO.read(input);
            if (image != null && image.getWidth() > 0) height = Math.max(1, maxWidth * image.getHeight() / image.getWidth());
        }
        int maxHeight = Units.toEMU(420);
        if (height > maxHeight) {
            width = Math.max(1, width * maxHeight / height);
            height = maxHeight;
        }
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setAlignment(alignment(imageAlignment));
        try (InputStream input = Files.newInputStream(path)) {
            paragraph.createRun().addPicture(input, pictureType(resource.mimeType()), resource.originalName(), width, height);
        }
        if (caption != null && !caption.isBlank()) {
            XWPFParagraph captionParagraph = document.createParagraph();
            captionParagraph.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun captionRun = captionParagraph.createRun();
            if (context.formalCourse) {
                captionParagraph.setStyle("PaperCaption");
                captionParagraph.setSpacingBefore(40);
                captionParagraph.setSpacingAfter(240);
            } else {
                captionParagraph.setSpacingBefore(105);
                captionParagraph.setSpacingAfter(105);
                configureRun(captionRun, "黑体", "Times New Roman", 10.5, true, false);
            }
            captionRun.setText(caption);
        }
    }

    private void renderTable(XWPFDocument document, JsonNode node, RenderContext context) {
        String caption = node.path("attrs").path("caption").asText("");
        if (!caption.isBlank()) {
            XWPFParagraph captionParagraph = document.createParagraph();
            captionParagraph.setAlignment(ParagraphAlignment.CENTER);
            XWPFRun captionRun = captionParagraph.createRun();
            if (context.formalCourse) {
                captionParagraph.setStyle("PaperCaption");
                captionParagraph.setSpacingBefore(40);
                captionParagraph.setSpacingAfter(240);
            } else {
                captionParagraph.setSpacingBefore(105);
                captionParagraph.setSpacingAfter(105);
                configureRun(captionRun, "黑体", "Times New Roman", 10.5, true, false);
            }
            captionRun.setText(caption);
        }
        int rows = Math.max(1, node.path("content").size());
        int columns = 1;
        for (JsonNode row : node.path("content")) columns = Math.max(columns, row.path("content").size());
        XWPFTable table = document.createTable(rows, columns);
        table.setTableAlignment(TableRowAlign.CENTER);
        boolean threeLine = "three-line".equals(node.path("attrs").path("tableStyle").asText("grid"));
        if (context.formalCourse) {
            table.removeBorders();
        } else if (threeLine) {
            table.removeBorders();
            table.setTopBorder(XWPFBorderType.SINGLE, 12, 0, "000000");
            table.setBottomBorder(XWPFBorderType.SINGLE, 12, 0, "000000");
            table.setInsideHBorder(XWPFBorderType.SINGLE, 4, 0, "000000");
        } else {
            table.setInsideHBorder(XWPFBorderType.SINGLE, 4, 0, "000000");
            table.setInsideVBorder(XWPFBorderType.SINGLE, 4, 0, "000000");
            table.setTopBorder(XWPFBorderType.SINGLE, 4, 0, "000000");
            table.setBottomBorder(XWPFBorderType.SINGLE, 4, 0, "000000");
            table.setLeftBorder(XWPFBorderType.SINGLE, 4, 0, "000000");
            table.setRightBorder(XWPFBorderType.SINGLE, 4, 0, "000000");
        }
        int rowIndex = 0;
        for (JsonNode row : node.path("content")) {
            int columnIndex = 0;
            for (JsonNode cellNode : row.path("content")) {
                XWPFTableCell cell = table.getRow(rowIndex).getCell(columnIndex++);
                while (cell.getParagraphs().size() > 1) cell.removeParagraph(1);
                XWPFParagraph paragraph = cell.getParagraphs().get(0);
                paragraph.setStyle(context.formalCourse ? "PaperTableText" : "PaperBody");
                if (context.formalCourse && "tableHeader".equals(cellNode.path("type").asText())) {
                    paragraph.setAlignment(ParagraphAlignment.CENTER);
                    var cellProperties = cell.getCTTc().isSetTcPr()
                            ? cell.getCTTc().getTcPr()
                            : cell.getCTTc().addNewTcPr();
                    var shading = cellProperties.isSetShd()
                            ? cellProperties.getShd()
                            : cellProperties.addNewShd();
                    shading.setFill("D9E2F3");
                }
                for (JsonNode block : cellNode.path("content")) {
                    for (JsonNode inline : block.path("content")) renderInline(paragraph, inline, context);
                }
            }
            rowIndex++;
        }
    }

    private void renderReferences(XWPFDocument document, PaperDocumentModel model) {
        if (model.references().isEmpty()) return;
        XWPFParagraph heading = document.createParagraph();
        heading.setStyle("PaperHeading1");
        heading.createRun().setText("参考文献");
        for (PaperDocumentModel.ReferenceItem reference : model.references()) {
            XWPFParagraph paragraph = document.createParagraph();
            paragraph.setStyle("PaperReference");
            int hanging = points(model.format().references().hangingIndentChars()
                    * model.format().references().fontSizePt()).intValue();
            paragraph.setIndentationLeft(hanging);
            paragraph.setIndentationHanging(hanging);
            Integer number = model.referenceNumbers().get(reference.id());
            paragraph.createRun().setText("[" + number + "] " + formatReference(reference, model.format().references().style()));
        }
    }

    private String formatReference(PaperDocumentModel.ReferenceItem reference, String style) {
        if (reference.formatted() != null && !reference.formatted().isBlank()) return reference.formatted();
        StringBuilder value = new StringBuilder();
        if ("APA".equals(style)) {
            value.append(reference.authors());
            if (reference.publicationYear() != null) value.append(" (").append(reference.publicationYear()).append(").");
            value.append(' ').append(reference.title()).append('.');
        } else if ("MLA".equals(style)) {
            value.append(reference.authors()).append(". “").append(reference.title()).append(".”");
        } else {
            value.append(reference.authors()).append(". ").append(reference.title()).append("[J].");
        }
        if (reference.source() != null && !reference.source().isBlank()) value.append(' ').append(reference.source());
        if (reference.publicationYear() != null && !"APA".equals(style)) value.append(", ").append(reference.publicationYear());
        if (reference.volume() != null && !reference.volume().isBlank()) value.append(", ").append(reference.volume());
        if (reference.issueNo() != null && !reference.issueNo().isBlank()) value.append('(').append(reference.issueNo()).append(')');
        if (reference.pages() != null && !reference.pages().isBlank()) value.append(": ").append(reference.pages());
        if (reference.doi() != null && !reference.doi().isBlank()) value.append(". DOI: ").append(reference.doi());
        return value.append('.').toString();
    }

    private void configureRun(XWPFRun run, String zh, String en, double size, boolean bold, boolean italic) {
        setFonts(run.getCTR().isSetRPr() ? run.getCTR().getRPr() : run.getCTR().addNewRPr(), zh, en);
        run.setFontSize(size);
        run.setBold(bold);
        run.setItalic(italic);
    }

    private static void setFonts(CTRPr properties, String zh, String en) {
        var fonts = properties.sizeOfRFontsArray() > 0 ? properties.getRFontsArray(0) : properties.addNewRFonts();
        fonts.setEastAsia(zh);
        fonts.setAscii(en);
        fonts.setHAnsi(en);
    }

    private Path resolveStoragePath(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) throw new BizException(500, "论文图片存储信息不完整");
        Path path = storageDirectory.resolve(storageKey).normalize();
        if (!path.startsWith(storageDirectory)) throw new BizException(500, "论文图片存储路径不合法");
        return path;
    }

    private int pictureType(String mimeType) {
        if ("image/png".equalsIgnoreCase(mimeType)) return XWPFDocument.PICTURE_TYPE_PNG;
        if ("image/jpeg".equalsIgnoreCase(mimeType) || "image/jpg".equalsIgnoreCase(mimeType)) {
            return XWPFDocument.PICTURE_TYPE_JPEG;
        }
        throw new BizException(500, "论文包含不支持的图片格式");
    }

    private static String headingStyle(int level) {
        if (level <= 1) return "PaperHeading1";
        return level == 2 ? "PaperHeading2" : "PaperHeading3";
    }

    private static ParagraphAlignment alignment(String value) {
        return switch (value == null ? "left" : value) {
            case "center" -> ParagraphAlignment.CENTER;
            case "right" -> ParagraphAlignment.RIGHT;
            case "justify" -> ParagraphAlignment.BOTH;
            default -> ParagraphAlignment.LEFT;
        };
    }

    private static STJc.Enum justification(String value) {
        return switch (value == null ? "left" : value) {
            case "center" -> STJc.CENTER;
            case "right" -> STJc.RIGHT;
            case "justify" -> STJc.BOTH;
            default -> STJc.LEFT;
        };
    }

    private static BigInteger twips(double millimeters) {
        return BigInteger.valueOf(Math.round(millimeters * 1440 / 25.4));
    }

    private static BigInteger points(double value) {
        return BigInteger.valueOf(Math.round(value * 20));
    }

    private static int printableWidthEmu(TemplateFormat format) {
        double widthMm = 210 - format.page().margins().leftMm() - format.page().margins().rightMm();
        return (int) Math.round(widthMm / 25.4 * Units.EMU_PER_INCH);
    }

    private static final class RenderContext {
        private final PaperDocumentModel model;
        private final boolean formalCourse;
        private final Map<Long, PaperDocumentModel.ResourceItem> resourcesById = new HashMap<>();
        private final Map<Long, List<PaperDocumentModel.ResourceItem>> resourcesByChapter;
        private final Set<Long> renderedResources = new HashSet<>();

        private RenderContext(PaperDocumentModel model) {
            this.model = model;
            this.formalCourse = model.paper().paperType() == com.papergen.domain.PaperType.course
                    && CoursePaperComplianceValidator.FORMAL_TEMPLATE_VERSION.equals(model.template().version());
            for (PaperDocumentModel.ResourceItem resource : model.resources()) resourcesById.put(resource.id(), resource);
            this.resourcesByChapter = model.resources().stream().collect(
                    java.util.stream.Collectors.groupingBy(PaperDocumentModel.ResourceItem::chapterId));
        }
    }
}

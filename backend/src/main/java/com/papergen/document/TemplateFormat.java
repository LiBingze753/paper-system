package com.papergen.document;

public record TemplateFormat(
        Page page,
        ParagraphStyle body,
        HeadingStyles headings,
        Header header,
        Footer footer,
        ReferenceStyle references) {

    public record Page(
            String size,
            Margins margins,
            double headerDistanceMm,
            double footerDistanceMm,
            boolean differentFirstPage) { }

    public record Margins(double topMm, double bottomMm, double leftMm, double rightMm) { }

    public record ParagraphStyle(
            String fontFamilyZh,
            String fontFamilyEn,
            double fontSizePt,
            boolean bold,
            String alignment,
            double lineSpacing,
            double firstLineIndentChars,
            double spaceBeforePt,
            double spaceAfterPt) { }

    public record HeadingStyles(ParagraphStyle h1, ParagraphStyle h2, ParagraphStyle h3) { }

    public record Header(
            boolean enabled,
            String text,
            String fontFamilyZh,
            String fontFamilyEn,
            double fontSizePt,
            String alignment) { }

    public record Footer(
            boolean enabled,
            String text,
            String fontFamilyZh,
            String fontFamilyEn,
            double fontSizePt,
            String alignment,
            PageNumber pageNumber) { }

    public record PageNumber(boolean enabled, String format, int startAt, String alignment) { }

    public record ReferenceStyle(
            String style,
            String fontFamilyZh,
            String fontFamilyEn,
            double fontSizePt,
            double lineSpacing,
            double hangingIndentChars) { }
}

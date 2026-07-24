package com.papergen.document;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TemplateFormatCodecTest {
    private ObjectMapper objectMapper;
    private TemplateFormatCodec codec;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        codec = new TemplateFormatCodec(objectMapper);
    }

    @Test
    void suppliesACompleteA4AcademicDefaultForLegacyEmptyFormats() throws Exception {
        TemplateFormat format = codec.decode(objectMapper.readTree("{}"));

        assertThat(format.page().size()).isEqualTo("A4");
        assertThat(format.page().margins().topMm()).isEqualTo(25.4);
        assertThat(format.page().margins().leftMm()).isEqualTo(31.7);
        assertThat(format.body().fontFamilyZh()).isEqualTo("宋体");
        assertThat(format.body().fontFamilyEn()).isEqualTo("Times New Roman");
        assertThat(format.body().fontSizePt()).isEqualTo(12.0);
        assertThat(format.body().firstLineIndentChars()).isEqualTo(2.0);
        assertThat(format.headings().h1().alignment()).isEqualTo("center");
        assertThat(format.footer().pageNumber().enabled()).isTrue();
    }

    @Test
    void upgradesTheExistingFlatFormatWithoutLosingUserValues() throws Exception {
        TemplateFormat format = codec.decode(objectMapper.readTree("""
                {
                  "fontFamily":"仿宋",
                  "fontSize":"小四",
                  "lineHeight":1.75,
                  "firstLineIndent":"2em",
                  "margin":{"top":"2.5cm","bottom":"2.6cm","left":"3cm","right":"2.8cm"},
                  "header":"计算机学院毕业论文",
                  "footer":"页码居中",
                  "heading":{"h1":{"fontFamily":"黑体","fontSize":"三号","align":"center","bold":true}}
                }
                """));

        assertThat(format.body().fontFamilyZh()).isEqualTo("仿宋");
        assertThat(format.body().fontSizePt()).isEqualTo(12.0);
        assertThat(format.body().lineSpacing()).isEqualTo(1.75);
        assertThat(format.page().margins().topMm()).isEqualTo(25.0);
        assertThat(format.header().text()).isEqualTo("计算机学院毕业论文");
        assertThat(format.footer().pageNumber().alignment()).isEqualTo("center");
        assertThat(format.headings().h1().fontFamilyZh()).isEqualTo("黑体");
        assertThat(format.headings().h1().fontSizePt()).isEqualTo(16.0);
    }

    @Test
    void rejectsUnknownFieldsAndOutOfRangeLayoutValues() throws Exception {
        assertThatThrownBy(() -> codec.decode(objectMapper.readTree("""
                {"page":{"size":"A4","margins":{"topMm":25,"bottomMm":25,"leftMm":30,"rightMm":30},"javascript":"bad"}}
                """)))
                .isInstanceOf(TemplateValidationException.class)
                .hasMessageContaining("javascript");

        assertThatThrownBy(() -> codec.decode(objectMapper.readTree("""
                {"body":{"fontSizePt":120,"lineSpacing":0.5,"firstLineIndentChars":30}}
                """)))
                .isInstanceOf(TemplateValidationException.class);
    }

    @Test
    void canonicalJsonRoundTripsWithoutChangingTheTypedModel() throws Exception {
        TemplateFormat original = codec.decode(objectMapper.readTree("{}"));
        String json = codec.encode(original);
        TemplateFormat restored = codec.decode(objectMapper.readTree(json));

        assertThat(restored).isEqualTo(original);
        assertThat(json).contains("\"page\"", "\"headings\"", "\"pageNumber\"");
    }

    @Test
    void acceptsTheCourseTemplateBottomMarginOfOneMillimetreOrMore() throws Exception {
        TemplateFormat format = codec.decode(objectMapper.readTree("""
                {"page":{"size":"A4","margins":{"topMm":20,"bottomMm":4.3,"leftMm":31.7,"rightMm":31.7},
                "headerDistanceMm":15,"footerDistanceMm":15,"differentFirstPage":false}}
                """));

        assertThat(format.page().margins().bottomMm()).isEqualTo(4.3);
    }
}

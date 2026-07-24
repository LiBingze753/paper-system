package com.papergen.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RichDocumentCodecTest {
    private ObjectMapper objectMapper;
    private RichDocumentCodec codec;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        codec = new RichDocumentCodec(objectMapper);
    }

    @Test
    void convertsLegacyPlainTextToCanonicalParagraphDocumentAndBack() throws Exception {
        String normalized = codec.normalize(null, "First line\nSecond line\n\nLast paragraph");
        JsonNode document = objectMapper.readTree(normalized);

        assertThat(document.path("type").asText()).isEqualTo("doc");
        assertThat(document.path("content")).hasSize(3);
        assertThat(document.path("content").get(0).path("type").asText()).isEqualTo("paragraph");
        assertThat(document.path("content").get(0).path("content").get(0).path("text").asText())
                .isEqualTo("First line\nSecond line");
        assertThat(document.path("content").get(1).path("content")).isEmpty();
        assertThat(codec.toPlainText(normalized)).isEqualTo("First line\nSecond line\n\nLast paragraph");
    }

    @Test
    void acceptsSupportedFormattingImagesTablesAndCitations() {
        String json = """
                {
                  "type":"doc",
                  "content":[
                    {"type":"heading","attrs":{"level":2,"textAlign":"center"},"content":[
                      {"type":"text","text":"Method","marks":[{"type":"bold"}]}
                    ]},
                    {"type":"paragraph","attrs":{"textAlign":"justify","firstLineIndent":2},"content":[
                      {"type":"text","text":"See "},
                      {"type":"citation","attrs":{"referenceId":9}}
                    ]},
                    {"type":"image","attrs":{"resourceId":3,"caption":"Figure 1","alignment":"center","widthPercent":70}},
                    {"type":"table","attrs":{"tableStyle":"three-line","caption":"Table 1"},"content":[
                      {"type":"tableRow","content":[
                        {"type":"tableHeader","content":[{"type":"paragraph","content":[{"type":"text","text":"Name"}]}]},
                        {"type":"tableHeader","content":[{"type":"paragraph","content":[{"type":"text","text":"Value"}]}]}
                      ]},
                      {"type":"tableRow","content":[
                        {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"A"}]}]},
                        {"type":"tableCell","content":[{"type":"paragraph","content":[{"type":"text","text":"1"}]}]}
                      ]}
                    ]}
                  ]
                }
                """;

        String normalized = codec.normalize(json, "ignored");

        assertThat(codec.toPlainText(normalized))
                .contains("Method", "See [9]", "Figure 1", "Name", "Value", "A", "1");
        assertThat(codec.resourceIds(normalized)).containsExactly(3L);
        assertThat(codec.referenceIds(normalized)).containsExactly(9L);
    }

    @Test
    void rejectsUnknownNodesAndDangerousOrUnknownAttributes() {
        assertThatThrownBy(() -> codec.normalize(
                "{\"type\":\"doc\",\"content\":[{\"type\":\"script\",\"content\":[]}]}", null))
                .isInstanceOf(RichDocumentValidationException.class)
                .hasMessageContaining("script");

        assertThatThrownBy(() -> codec.normalize(
                "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"attrs\":{\"onclick\":\"alert(1)\"}}]}", null))
                .isInstanceOf(RichDocumentValidationException.class)
                .hasMessageContaining("onclick");
    }

    @Test
    void rejectsInvalidNodeAttributesAndOversizedDocuments() {
        assertThatThrownBy(() -> codec.normalize(
                "{\"type\":\"doc\",\"content\":[{\"type\":\"heading\",\"attrs\":{\"level\":8}}]}", null))
                .isInstanceOf(RichDocumentValidationException.class)
                .hasMessageContaining("level");
        assertThatThrownBy(() -> codec.normalize(
                "{\"type\":\"doc\",\"content\":[{\"type\":\"image\",\"attrs\":{\"resourceId\":0,\"widthPercent\":101}}]}", null))
                .isInstanceOf(RichDocumentValidationException.class);

        String oversized = "x".repeat(RichDocumentCodec.MAX_JSON_LENGTH + 1);
        assertThatThrownBy(() -> codec.normalize(oversized, null))
                .isInstanceOf(RichDocumentValidationException.class)
                .hasMessageContaining("too large");
    }

    @Test
    void rejectsMalformedJsonAndNonDocumentRoot() {
        assertThatThrownBy(() -> codec.normalize("not-json", null))
                .isInstanceOf(RichDocumentValidationException.class)
                .hasMessageContaining("valid JSON");
        assertThatThrownBy(() -> codec.normalize("{\"type\":\"paragraph\"}", null))
                .isInstanceOf(RichDocumentValidationException.class)
                .hasMessageContaining("doc");
    }

    @Test
    void acceptsTiptapTableCellColumnWidthAttributes() {
        String json = """
                {"type":"doc","content":[
                  {"type":"table","attrs":{"tableStyle":"grid","caption":""},"content":[
                    {"type":"tableRow","content":[
                      {"type":"tableCell","attrs":{"colspan":1,"rowspan":1,"colwidth":null},
                       "content":[{"type":"paragraph","content":[]}]},
                      {"type":"tableCell","attrs":{"colspan":1,"rowspan":1,"colwidth":[120]},
                       "content":[{"type":"paragraph","content":[]}]}
                    ]}
                  ]}
                ]}
                """;

        assertThat(codec.normalize(json, null)).contains("\"colwidth\":[120]");
    }

    @Test
    void acceptsNullDefaultAttributesEmittedByTiptapExtensions() {
        String json = """
                {"type":"doc","content":[
                  {"type":"paragraph","attrs":{"textAlign":null,"firstLineIndent":0},"content":[]},
                  {"type":"table","attrs":{"tableStyle":"grid","caption":""},"content":[
                    {"type":"tableRow","content":[
                      {"type":"tableHeader","attrs":{"colspan":1,"rowspan":1,"colwidth":null,"align":null},
                       "content":[{"type":"paragraph","attrs":{"textAlign":null,"firstLineIndent":0},"content":[]}]}
                    ]}
                  ]}
                ]}
                """;

        assertThat(codec.normalize(json, null)).contains("\"textAlign\":null", "\"align\":null");
    }

    @Test
    void acceptsValidatedBulletAndOrderedListNodesAndKeepsTheirText() {
        String json = """
                {"type":"doc","content":[
                  {"type":"bulletList","content":[
                    {"type":"listItem","content":[
                      {"type":"paragraph","content":[{"type":"text","text":"要点一"}]},
                      {"type":"bulletList","content":[
                        {"type":"listItem","content":[
                          {"type":"paragraph","content":[{"type":"text","text":"嵌套要点"}]}
                        ]}
                      ]}
                    ]}
                  ]},
                  {"type":"orderedList","attrs":{"start":3},"content":[
                    {"type":"listItem","content":[
                      {"type":"paragraph","content":[{"type":"text","text":"步骤三"}]}
                    ]}
                  ]}
                ]}
                """;

        String normalized = codec.normalize(json, null);

        assertThat(normalized).contains("\"type\":\"bulletList\"", "\"type\":\"orderedList\"",
                "\"type\":\"listItem\"", "\"start\":3");
        assertThat(codec.toPlainText(normalized)).contains("要点一", "嵌套要点", "步骤三");
    }

    @Test
    void rejectsListItemsOutsideListsAndInvalidOrderedListStarts() {
        assertThatThrownBy(() -> codec.normalize("""
                {"type":"doc","content":[
                  {"type":"listItem","content":[{"type":"paragraph","content":[]}]}
                ]}
                """, null))
                .isInstanceOf(RichDocumentValidationException.class)
                .hasMessageContaining("listItem");
        assertThatThrownBy(() -> codec.normalize("""
                {"type":"doc","content":[
                  {"type":"orderedList","attrs":{"start":0},"content":[]}
                ]}
                """, null))
                .isInstanceOf(RichDocumentValidationException.class)
                .hasMessageContaining("start");
    }
}

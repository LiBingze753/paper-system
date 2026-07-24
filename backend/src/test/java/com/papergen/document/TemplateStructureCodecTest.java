package com.papergen.document;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.domain.PaperType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TemplateStructureCodecTest {
    private ObjectMapper objectMapper;
    private TemplateStructureCodec codec;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        codec = new TemplateStructureCodec(objectMapper);
    }

    @Test
    void normalizesEditableRequiredAndNestedChapterFields() throws Exception {
        JsonNode result = codec.normalize(objectMapper.readTree("""
                [
                  {"key":"cover","title":"封面","required":true,"editable":false},
                  {"key":"body","title":"正文","children":[{"key":"intro","title":"引言"}]},
                  {"key":"references","title":"参考文献"}
                ]
                """));

        assertThat(result.isArray()).isTrue();
        assertThat(result.get(0).path("editable").asBoolean()).isFalse();
        assertThat(result.get(1).path("required").asBoolean()).isFalse();
        assertThat(result.get(1).path("editable").asBoolean()).isTrue();
        assertThat(result.get(1).path("maxLevel").asInt()).isEqualTo(3);
        assertThat(result.get(1).path("children").get(0).path("key").asText()).isEqualTo("intro");
    }

    @Test
    void rejectsDuplicateKeysUnknownFieldsAndExcessiveDepth() throws Exception {
        assertThatThrownBy(() -> codec.normalize(objectMapper.readTree("""
                [{"key":"same","title":"A"},{"key":"same","title":"B"}]
                """)))
                .isInstanceOf(TemplateValidationException.class)
                .hasMessageContaining("same");
        assertThatThrownBy(() -> codec.normalize(objectMapper.readTree("""
                [{"key":"body","title":"正文","onclick":"bad"}]
                """)))
                .isInstanceOf(TemplateValidationException.class)
                .hasMessageContaining("onclick");
        assertThatThrownBy(() -> codec.normalize(objectMapper.readTree("""
                [{"key":"a","title":"A","children":[{"key":"b","title":"B","children":[{"key":"c","title":"C","children":[{"key":"d","title":"D"}]}]}]}]
                """)))
                .isInstanceOf(TemplateValidationException.class)
                .hasMessageContaining("层级");
    }

    @Test
    void validatesRequiredFixedSectionsForEachPaperType() throws Exception {
        JsonNode courseReady = objectMapper.readTree("""
                [
                  {"key":"cover","title":"封面"},
                  {"key":"abstract_zh","title":"摘要"},
                  {"key":"keywords_zh","title":"关键词"},
                  {"key":"body","title":"正文"},
                  {"key":"references","title":"参考文献"}
                ]
                """);
        codec.validateRequiredSections(courseReady, PaperType.course);

        JsonNode incompleteCourse = objectMapper.readTree("""
                [
                  {"key":"cover","title":"封面"},
                  {"key":"body","title":"正文"},
                  {"key":"references","title":"参考文献"}
                ]
                """);
        assertThatThrownBy(() -> codec.validateRequiredSections(incompleteCourse, PaperType.course))
                .isInstanceOf(TemplateValidationException.class)
                .hasMessageContaining("abstract_zh");

        JsonNode incompleteGraduation = objectMapper.readTree("""
                [
                  {"key":"cover","title":"封面"},
                  {"key":"abstract_zh","title":"摘要"},
                  {"key":"keywords_zh","title":"关键词"},
                  {"key":"body","title":"正文"},
                  {"key":"references","title":"参考文献"}
                ]
                """);
        assertThatThrownBy(() -> codec.validateRequiredSections(incompleteGraduation, PaperType.graduation))
                .isInstanceOf(TemplateValidationException.class)
                .hasMessageContaining("originality");

        JsonNode complete = objectMapper.readTree("""
                [
                  {"key":"cover","title":"封面"},
                  {"key":"originality","title":"原创声明"},
                  {"key":"abstract_zh","title":"中文摘要"},
                  {"key":"keywords_zh","title":"中文关键词"},
                  {"key":"abstract_en","title":"英文摘要"},
                  {"key":"keywords_en","title":"英文关键词"},
                  {"key":"toc","title":"目录"},
                  {"key":"body","title":"正文"},
                  {"key":"references","title":"参考文献"},
                  {"key":"appendix","title":"附录"},
                  {"key":"acknowledgements","title":"致谢"},
                  {"key":"back_cover","title":"封底"}
                ]
                """);
        codec.validateRequiredSections(complete, PaperType.graduation);
        codec.validateRequiredSections(complete, PaperType.project);
    }

    @Test
    void requiresTheCourseReportSummaryAndFreeStudentBody() throws Exception {
        JsonNode completeCourse = formalCourseStructure();
        codec.validateRequiredSections(completeCourse, PaperType.course);

        JsonNode missingSemanticSlot = completeCourse.deepCopy();
        ((com.fasterxml.jackson.databind.node.ArrayNode) missingSemanticSlot.get(2).get("children")).remove(0);
        assertThatThrownBy(() -> codec.validateRequiredSections(missingSemanticSlot, PaperType.course))
                .isInstanceOf(TemplateValidationException.class)
                .hasMessageContaining("report_body");
    }

    @Test
    void rejectsReorderedFormalCourseContainersAndSlots() throws Exception {
        JsonNode reorderedTopLevel = formalCourseStructure();
        swap((com.fasterxml.jackson.databind.node.ArrayNode) reorderedTopLevel, 1, 2);
        assertThatThrownBy(() -> codec.validateRequiredSections(reorderedTopLevel, PaperType.course))
                .isInstanceOf(TemplateValidationException.class);

        JsonNode reorderedSummary = formalCourseStructure();
        swap((com.fasterxml.jackson.databind.node.ArrayNode) reorderedSummary.get(1).get("children"), 0, 1);
        assertThatThrownBy(() -> codec.validateRequiredSections(reorderedSummary, PaperType.course))
                .isInstanceOf(TemplateValidationException.class);

    }

    @Test
    void rejectsMisplacedAndExtraFormalCourseNodes() throws Exception {
        JsonNode misplaced = formalCourseStructure();
        var summaryChildren = (com.fasterxml.jackson.databind.node.ArrayNode) misplaced.get(1).get("children");
        var bodyChildren = (com.fasterxml.jackson.databind.node.ArrayNode) misplaced.get(2).get("children");
        bodyChildren.insert(0, summaryChildren.remove(0));
        assertThatThrownBy(() -> codec.validateRequiredSections(misplaced, PaperType.course))
                .isInstanceOf(TemplateValidationException.class);

        JsonNode extraTopLevel = formalCourseStructure();
        ((com.fasterxml.jackson.databind.node.ArrayNode) extraTopLevel).addObject()
                .put("key", "extra").put("title", "Extra").put("required", false).put("editable", true);
        assertThatThrownBy(() -> codec.validateRequiredSections(extraTopLevel, PaperType.course))
                .isInstanceOf(TemplateValidationException.class);

        JsonNode extraLeafChild = formalCourseStructure();
        ((com.fasterxml.jackson.databind.node.ObjectNode) extraLeafChild.get(0)).putArray("children").addObject()
                .put("key", "unexpected_cover_child").put("title", "Extra")
                .put("required", false).put("editable", true);
        assertThatThrownBy(() -> codec.validateRequiredSections(extraLeafChild, PaperType.course))
                .isInstanceOf(TemplateValidationException.class);
    }

    @Test
    void rejectsChangedFormalCourseGeneratedAndEditableSemantics() throws Exception {
        JsonNode editableGeneratedContainer = formalCourseStructure();
        ((com.fasterxml.jackson.databind.node.ObjectNode) editableGeneratedContainer.get(1)).put("editable", true);
        assertThatThrownBy(() -> codec.validateRequiredSections(editableGeneratedContainer, PaperType.course))
                .isInstanceOf(TemplateValidationException.class);

        JsonNode nonEditableContentSlot = formalCourseStructure();
        ((com.fasterxml.jackson.databind.node.ObjectNode) nonEditableContentSlot.get(2).get("children").get(0))
                .put("editable", false);
        assertThatThrownBy(() -> codec.validateRequiredSections(nonEditableContentSlot, PaperType.course))
                .isInstanceOf(TemplateValidationException.class);

        JsonNode requiredReferences = formalCourseStructure();
        ((com.fasterxml.jackson.databind.node.ObjectNode) requiredReferences.get(3)).put("required", true);
        assertThatThrownBy(() -> codec.validateRequiredSections(requiredReferences, PaperType.course))
                .isInstanceOf(TemplateValidationException.class);
    }

    private JsonNode formalCourseStructure() throws Exception {
        return objectMapper.readTree("""
                [
                  {"key":"cover","title":"Cover","required":true,"editable":false,"maxLevel":1},
                  {"key":"report_summary","title":"Report summary","required":true,"editable":false,"maxLevel":1,"children":[
                    {"key":"summary_methods","title":"Methods","required":true,"editable":true,"maxLevel":1},
                    {"key":"summary_best_performance","title":"Performance","required":true,"editable":true,"maxLevel":1},
                    {"key":"summary_word_count","title":"Words","required":true,"editable":true,"maxLevel":1},
                    {"key":"summary_code_lines","title":"Code","required":true,"editable":true,"maxLevel":1}]},
                  {"key":"body","title":"Body","required":true,"editable":false,"maxLevel":1,"children":[
                    {"key":"report_body","title":"Student body","required":true,"editable":true,"maxLevel":3}]},
                  {"key":"references","title":"References","required":false,"editable":false,"maxLevel":1}
                ]
                """);
    }

    private static void swap(com.fasterxml.jackson.databind.node.ArrayNode nodes, int left, int right) {
        JsonNode value = nodes.get(left);
        nodes.set(left, nodes.get(right));
        nodes.set(right, value);
    }
}

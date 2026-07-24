package com.papergen.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papergen.document.PaperDocumentAssembler;
import com.papergen.document.PaperDocumentModel;
import com.papergen.document.TemplateFormatCodec;
import com.papergen.document.XhtmlPaperRenderer;
import com.papergen.domain.PaperStatus;
import com.papergen.domain.PaperType;
import com.papergen.entity.Paper;
import com.papergen.service.PaperCrudService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PreviewControllerTest {
    @Test
    void authorizesThenReturnsRenderedPreviewAndResourceIds() {
        PaperCrudService papers = mock(PaperCrudService.class);
        PaperDocumentAssembler assembler = mock(PaperDocumentAssembler.class);
        XhtmlPaperRenderer renderer = mock(XhtmlPaperRenderer.class);
        ObjectMapper mapper = new ObjectMapper();
        PaperDocumentModel model = new PaperDocumentModel(
                new PaperDocumentModel.PaperInfo(1L, "Paper", PaperType.course, PaperStatus.draft,
                        "Student", "College", "Teacher"),
                new PaperDocumentModel.TemplateInfo(1L, 1L, "1.0.0", mapper.createArrayNode()),
                new TemplateFormatCodec(mapper).defaults(), List.of(),
                List.of(new PaperDocumentModel.ResourceItem(4L, 2L, "image/png", "a.png", "a.png", "")),
                List.of(), Map.of());
        when(assembler.assemble(1L)).thenReturn(model);
        when(renderer.render(model)).thenReturn("<!DOCTYPE html><html></html>");
        PreviewController controller = new PreviewController(papers, assembler, renderer);

        var response = controller.preview(1L).getData();

        verify(papers).requireVisible(1L);
        assertThat(response.xhtml()).contains("<!DOCTYPE html>");
        assertThat(response.resourceIds()).containsExactly(4L);
        assertThat(response.page().size()).isEqualTo("A4");
    }
}

package com.papergen.controller;

import com.papergen.common.GlobalExceptionHandler;
import com.papergen.dto.ReferenceReorderRequest;
import com.papergen.entity.Reference;
import com.papergen.service.DocxExport;
import com.papergen.service.DocxExportService;
import com.papergen.service.ReferenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReferenceAndDocxControllerTest {
    private ReferenceService referenceService;
    private DocxExportService exportService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        referenceService = mock(ReferenceService.class);
        exportService = mock(DocxExportService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new ReferenceController(referenceService),
                        new DocxExportController(exportService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listUsesFrozenNestedReferencePath() throws Exception {
        Reference reference = new Reference();
        reference.setId(2L);
        when(referenceService.list(1L)).thenReturn(List.of(reference));

        mockMvc.perform(get("/api/v1/papers/1/references"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].id").value(2));

        verify(referenceService).list(1L);
    }

    @Test
    void reorderUsesFrozenNestedReferencePath() throws Exception {
        when(referenceService.reorder(any(), any(ReferenceReorderRequest.class))).thenReturn(List.of());

        mockMvc.perform(post("/api/v1/papers/1/references/reorder")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"referenceIds\":[3,1,2]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(referenceService).reorder(any(), any(ReferenceReorderRequest.class));
    }

    @Test
    void exportReturnsDocxBytesAndAttachmentHeaders() throws Exception {
        byte[] bytes = new byte[]{1, 2, 3};
        when(exportService.export(1L)).thenReturn(new DocxExport("示例.docx", bytes));

        mockMvc.perform(get("/api/v1/papers/1/export/docx"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("attachment")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("UTF-8''")))
                .andExpect(content().bytes(bytes));

        verify(exportService).export(1L);
    }
}

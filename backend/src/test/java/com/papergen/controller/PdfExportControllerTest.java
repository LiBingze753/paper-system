package com.papergen.controller;

import com.papergen.service.PdfExport;
import com.papergen.service.PdfExportService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PdfExportControllerTest {
    @Test
    void returnsPdfBytesAndUtf8AttachmentFilename() throws Exception {
        PdfExportService service = mock(PdfExportService.class);
        byte[] bytes = new byte[]{'%', 'P', 'D', 'F'};
        when(service.export(1L)).thenReturn(new PdfExport("示例论文.pdf", bytes));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new PdfExportController(service)).build();

        mvc.perform(get("/api/v1/papers/1/export/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("attachment")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("UTF-8''")))
                .andExpect(content().bytes(bytes));

        verify(service).export(1L);
    }
}

package com.papergen.controller;

import com.papergen.service.DocxExport;
import com.papergen.service.DocxExportService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/v1/papers/{paperId}/export")
public class DocxExportController {
    private static final MediaType DOCX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    private final DocxExportService exportService;

    public DocxExportController(DocxExportService exportService) {
        this.exportService = exportService;
    }

    @GetMapping("/docx")
    public ResponseEntity<byte[]> exportDocx(@PathVariable Long paperId) {
        DocxExport exported = exportService.export(paperId);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(exported.filename(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(DOCX_MEDIA_TYPE)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentLength(exported.bytes().length)
                .body(exported.bytes());
    }
}

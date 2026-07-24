package com.papergen.controller;

import com.papergen.common.ApiResponse;
import com.papergen.entity.PaperResource;
import com.papergen.service.ResourceService;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1/resources")
public class ResourceController {
    private final ResourceService service;

    public ResourceController(ResourceService service) { this.service = service; }

    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<PaperResource> upload(@RequestParam Long paperId,
                                             @RequestParam Long chapterId,
                                             @RequestParam MultipartFile file) {
        return ApiResponse.ok(service.upload(paperId, chapterId, file));
    }

    @GetMapping
    public ApiResponse<List<PaperResource>> list(@RequestParam Long chapterId) {
        return ApiResponse.ok(service.list(chapterId));
    }

    @GetMapping("/{id}/content")
    public ResponseEntity<ByteArrayResource> content(@PathVariable Long id) {
        ResourceService.ResourceContent content = service.content(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(content.mimeType()))
                .contentLength(content.bytes().length)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(content.originalName(), StandardCharsets.UTF_8).build().toString())
                .body(new ByteArrayResource(content.bytes()));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ApiResponse.ok();
    }
}

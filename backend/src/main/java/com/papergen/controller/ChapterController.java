package com.papergen.controller;

import com.papergen.common.ApiResponse;
import com.papergen.dto.ChapterUpdateRequest;
import com.papergen.entity.PaperChapter;
import com.papergen.service.ChapterService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/papers/{paperId}/chapters")
public class ChapterController {
    private final ChapterService service;

    public ChapterController(ChapterService service) { this.service = service; }

    @PutMapping("/{chapterId}")
    public ApiResponse<PaperChapter> update(@PathVariable Long paperId,
                                            @PathVariable Long chapterId,
                                            @Valid @RequestBody ChapterUpdateRequest request) {
        return ApiResponse.ok(service.update(paperId, chapterId, request));
    }
}

package com.papergen.controller;

import com.papergen.common.ApiResponse;
import com.papergen.dto.AnnotationCreateRequest;
import com.papergen.dto.AnnotationUpdateRequest;
import com.papergen.dto.PaperDetailResponse;
import com.papergen.dto.PaperReviewRequest;
import com.papergen.dto.PaperSubmitRequest;
import com.papergen.entity.Annotation;
import com.papergen.entity.ReviewRecord;
import com.papergen.entity.SubmissionSnapshot;
import com.papergen.service.PaperService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/v1/papers", "/api/v1/paper"})
public class PaperController {
    private final PaperService paperService;

    public PaperController(PaperService paperService) {
        this.paperService = paperService;
    }

    @PostMapping("/submit")
    public ApiResponse<SubmissionSnapshot> submit(@Valid @RequestBody PaperSubmitRequest request) {
        return ApiResponse.ok(paperService.submit(request));
    }

    /**
     * @deprecated Use the canonical {@code POST /api/v1/reviews} endpoint.
     */
    @Deprecated
    @PostMapping("/review")
    public ApiResponse<ReviewRecord> review(@Valid @RequestBody PaperReviewRequest request) {
        return ApiResponse.ok(paperService.review(request));
    }

    @GetMapping("/detail/{paperId}")
    public ApiResponse<PaperDetailResponse> detail(@PathVariable Long paperId) {
        return ApiResponse.ok(paperService.detail(paperId));
    }

    @GetMapping("/history/{paperId}")
    public ApiResponse<List<Map<String, Object>>> history(@PathVariable Long paperId) {
        return ApiResponse.ok(paperService.timeline(paperId));
    }

    @GetMapping("/annotation/{paperId}")
    public ApiResponse<List<Map<String, Object>>> listAnnotations(@PathVariable Long paperId) {
        return ApiResponse.ok(paperService.listAnnotations(paperId));
    }

    @PostMapping("/annotation")
    public ApiResponse<Annotation> createAnnotation(@Valid @RequestBody AnnotationCreateRequest request) {
        return ApiResponse.ok(paperService.addAnnotation(request));
    }

    @PutMapping("/annotation/{id}")
    public ApiResponse<Annotation> updateAnnotation(@PathVariable Long id,
                                                    @Valid @RequestBody AnnotationUpdateRequest request) {
        return ApiResponse.ok(paperService.updateAnnotation(id, request));
    }

    @DeleteMapping("/annotation/{id}")
    public ApiResponse<Void> deleteAnnotation(@PathVariable Long id) {
        paperService.deleteAnnotation(id);
        return ApiResponse.ok();
    }
}

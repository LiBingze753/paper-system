package com.papergen.controller;

import com.papergen.common.ApiResponse;
import com.papergen.dto.PaperReviewRequest;
import com.papergen.entity.ReviewRecord;
import com.papergen.service.PaperService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/reviews")
public class ReviewController {
    private final PaperService paperService;

    public ReviewController(PaperService paperService) {
        this.paperService = paperService;
    }

    @PostMapping
    public ApiResponse<ReviewRecord> review(@Valid @RequestBody PaperReviewRequest request) {
        return ApiResponse.ok(paperService.review(request));
    }

    @GetMapping("/pending")
    public ApiResponse<List<Map<String, Object>>> pending() {
        return ApiResponse.ok(paperService.pendingReviews());
    }

    @GetMapping("/snapshots/{id}")
    public ApiResponse<Map<String, Object>> snapshot(@PathVariable Long id) {
        return ApiResponse.ok(paperService.snapshot(id));
    }
}

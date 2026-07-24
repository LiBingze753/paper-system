package com.papergen.controller;

import com.papergen.common.ApiResponse;
import com.papergen.dto.ReferenceCreateRequest;
import com.papergen.dto.ReferenceReorderRequest;
import com.papergen.entity.Reference;
import com.papergen.service.ReferenceService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/papers/{paperId}/references")
public class ReferenceController {
    private final ReferenceService referenceService;

    public ReferenceController(ReferenceService referenceService) {
        this.referenceService = referenceService;
    }

    @GetMapping
    public ApiResponse<List<Reference>> list(@PathVariable Long paperId) {
        return ApiResponse.ok(referenceService.list(paperId));
    }

    @PostMapping
    public ApiResponse<Reference> create(@PathVariable Long paperId,
                                         @Valid @RequestBody ReferenceCreateRequest request) {
        return ApiResponse.ok(referenceService.create(paperId, request));
    }

    @PutMapping("/{referenceId}")
    public ApiResponse<Reference> update(@PathVariable Long paperId,
                                         @PathVariable Long referenceId,
                                         @Valid @RequestBody ReferenceCreateRequest request) {
        return ApiResponse.ok(referenceService.update(paperId, referenceId, request));
    }

    @DeleteMapping("/{referenceId}")
    public ApiResponse<Void> delete(@PathVariable Long paperId, @PathVariable Long referenceId) {
        referenceService.delete(paperId, referenceId);
        return ApiResponse.ok();
    }

    @PostMapping("/reorder")
    public ApiResponse<List<Reference>> reorder(@PathVariable Long paperId,
                                                @Valid @RequestBody ReferenceReorderRequest request) {
        return ApiResponse.ok(referenceService.reorder(paperId, request));
    }
}

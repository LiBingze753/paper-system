package com.papergen.controller;

import com.papergen.common.ApiResponse;
import com.papergen.dto.StatusRequest;
import com.papergen.dto.TemplateSaveRequest;
import com.papergen.domain.EnableStatus;
import com.papergen.domain.PaperType;
import com.papergen.entity.PaperTemplate;
import com.papergen.entity.TemplateVersion;
import com.papergen.service.TemplateService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/templates")
public class TemplateController {
    private final TemplateService templateService;

    public TemplateController(TemplateService templateService) {
        this.templateService = templateService;
    }

    @GetMapping
    public ApiResponse<List<PaperTemplate>> list(
            @RequestParam(required = false) Long collegeId,
            @RequestParam(required = false) PaperType paperType,
            @RequestParam(required = false) EnableStatus status) {
        return ApiResponse.ok(templateService.list(collegeId, paperType, status));
    }

    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable Long id) {
        return ApiResponse.ok(templateService.detail(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('admin')")
    public ApiResponse<Map<String, Object>> create(@Valid @RequestBody TemplateSaveRequest request) {
        return ApiResponse.ok(templateService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('admin')")
    public ApiResponse<Map<String, Object>> publish(@PathVariable Long id,
                                                    @Valid @RequestBody TemplateSaveRequest request) {
        return ApiResponse.ok(templateService.publishNewVersion(id, request));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('admin')")
    public ApiResponse<PaperTemplate> status(@PathVariable Long id, @Valid @RequestBody StatusRequest request) {
        return ApiResponse.ok(templateService.updateStatus(id, request));
    }

    @GetMapping("/{id}/versions")
    public ApiResponse<List<TemplateVersion>> versions(@PathVariable Long id) {
        return ApiResponse.ok(templateService.versions(id));
    }

    @GetMapping("/{id}/versions/{ver}")
    public ApiResponse<Map<String, Object>> versionDetail(@PathVariable Long id, @PathVariable("ver") String ver) {
        return ApiResponse.ok(templateService.versionDetail(id, ver));
    }
}

package com.papergen.controller;

import com.papergen.common.ApiResponse;
import com.papergen.domain.EnableStatus;
import com.papergen.dto.CollegeRequest;
import com.papergen.entity.College;
import com.papergen.service.CollegeService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/colleges")
public class CollegeController {
    private final CollegeService collegeService;

    public CollegeController(CollegeService collegeService) {
        this.collegeService = collegeService;
    }

    @GetMapping
    public ApiResponse<List<College>> list(@RequestParam(required = false) EnableStatus status) {
        return ApiResponse.ok(collegeService.list(status));
    }

    @PostMapping
    @PreAuthorize("hasRole('admin')")
    public ApiResponse<College> create(@Valid @RequestBody CollegeRequest request) {
        return ApiResponse.ok(collegeService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('admin')")
    public ApiResponse<College> update(@PathVariable Long id, @Valid @RequestBody CollegeRequest request) {
        return ApiResponse.ok(collegeService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('admin')")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        collegeService.delete(id);
        return ApiResponse.ok();
    }
}

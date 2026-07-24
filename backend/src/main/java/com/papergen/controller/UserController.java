package com.papergen.controller;

import com.papergen.common.ApiResponse;
import com.papergen.domain.EnableStatus;
import com.papergen.domain.UserRole;
import com.papergen.dto.PasswordResetRequest;
import com.papergen.dto.StatusRequest;
import com.papergen.dto.UserCreateRequest;
import com.papergen.dto.UserUpdateRequest;
import com.papergen.dto.UserView;
import com.papergen.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
@PreAuthorize("hasRole('admin')")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public ApiResponse<List<UserView>> list(
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) Long collegeId,
            @RequestParam(required = false) EnableStatus status) {
        return ApiResponse.ok(userService.list(role, collegeId, status));
    }

    @GetMapping("/{id}")
    public ApiResponse<UserView> get(@PathVariable Long id) {
        return ApiResponse.ok(userService.get(id));
    }

    @PostMapping
    public ApiResponse<UserView> create(@Valid @RequestBody UserCreateRequest request) {
        return ApiResponse.ok(userService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<UserView> update(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest request) {
        return ApiResponse.ok(userService.update(id, request));
    }

    @PutMapping("/{id}/status")
    public ApiResponse<UserView> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request) {
        return ApiResponse.ok(userService.updateStatus(id, request));
    }

    @PutMapping("/{id}/password")
    public ApiResponse<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody PasswordResetRequest request) {
        userService.resetPassword(id, request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        userService.delete(id);
        return ApiResponse.ok();
    }
}

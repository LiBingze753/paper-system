package com.papergen.controller;

import com.papergen.common.ApiResponse;
import com.papergen.dto.ChangePasswordRequest;
import com.papergen.dto.LoginRequest;
import com.papergen.dto.LoginResponse;
import com.papergen.dto.RegisterRequest;
import com.papergen.dto.UserView;
import com.papergen.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @PostMapping("/register")
    public ApiResponse<UserView> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok(authService.register(request));
    }

    @GetMapping("/colleges")
    public ApiResponse<List<Map<String, Object>>> registerColleges() {
        return ApiResponse.ok(authService.listRegisterColleges());
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        // JWT 无状态：客户端丢弃 token；后续可接黑名单
        return ApiResponse.ok();
    }

    @GetMapping("/me")
    public ApiResponse<UserView> me() {
        return ApiResponse.ok(authService.me());
    }

    @PutMapping("/password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(request);
        return ApiResponse.ok();
    }
}

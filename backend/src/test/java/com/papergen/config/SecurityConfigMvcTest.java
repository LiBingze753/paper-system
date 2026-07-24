package com.papergen.config;

import com.papergen.common.ApiResponse;
import com.papergen.security.JwtAuthFilter;
import com.papergen.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = SecurityConfigMvcTest.ProtectedController.class)
@Import({SecurityConfig.class, JwtAuthFilter.class, SecurityConfigMvcTest.ProtectedController.class})
class SecurityConfigMvcTest {
    @Autowired
    MockMvc mockMvc;

    @MockBean
    JwtService jwtService;

    @Test
    void anonymousRequestReturnsUnauthorizedStatusAndEnvelope() throws Exception {
        mockMvc.perform(get("/test/protected"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    @WithMockUser(roles = "student")
    void wrongRoleReturnsForbiddenStatusAndEnvelope() throws Exception {
        mockMvc.perform(get("/test/admin"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @RestController
    public static class ProtectedController {
        @GetMapping("/test/protected")
        ApiResponse<String> protectedEndpoint() {
            return ApiResponse.ok("protected");
        }

        @GetMapping("/test/admin")
        @PreAuthorize("hasRole('admin')")
        ApiResponse<String> adminEndpoint() {
            return ApiResponse.ok("admin");
        }
    }
}

package com.papergen.controller;

import com.papergen.common.GlobalExceptionHandler;
import com.papergen.config.SecurityConfig;
import com.papergen.dto.PaperDetailResponse;
import com.papergen.entity.ReviewRecord;
import com.papergen.security.JwtAuthFilter;
import com.papergen.security.JwtService;
import com.papergen.service.PaperService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = {PaperController.class, ReviewController.class},
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = GlobalExceptionHandler.class))
@Import({SecurityConfig.class, JwtAuthFilter.class})
class PaperContractMvcTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PaperService paperService;

    @MockBean
    private JwtService jwtService;

    @Test
    void canonicalPaperDetailUsesPluralPath() throws Exception {
        when(paperService.detail(1L)).thenReturn(new PaperDetailResponse());

        mockMvc.perform(get("/api/v1/papers/detail/1")
                        .with(user("student").roles("student")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("success"));

        verify(paperService).detail(1L);
    }

    @Test
    void compatibilityPaperDetailKeepsSingularPath() throws Exception {
        when(paperService.detail(1L)).thenReturn(new PaperDetailResponse());

        mockMvc.perform(get("/api/v1/paper/detail/1")
                        .with(user("student").roles("student")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("success"));

        verify(paperService).detail(1L);
    }

    @Test
    void canonicalReviewUsesDedicatedReviewsPath() throws Exception {
        when(paperService.review(any())).thenReturn(new ReviewRecord());

        mockMvc.perform(post("/api/v1/reviews")
                        .with(user("teacher").roles("teacher"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paperId\":1,\"action\":\"RETURN\",\"returnReason\":\"Needs revision\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("success"));

        verify(paperService).review(any());
    }

    @Test
    void canonicalPaperPathRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/papers/detail/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    void pendingReviewsUseFrozenPath() throws Exception {
        when(paperService.pendingReviews()).thenReturn(java.util.List.of());

        mockMvc.perform(get("/api/v1/reviews/pending")
                        .with(user("teacher").roles("teacher")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(paperService).pendingReviews();
    }

    @Test
    void snapshotQueryUsesFrozenPath() throws Exception {
        when(paperService.snapshot(9L)).thenReturn(java.util.Map.of("id", 9L));

        mockMvc.perform(get("/api/v1/reviews/snapshots/9")
                        .with(user("teacher").roles("teacher")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(9));

        verify(paperService).snapshot(9L);
    }
}

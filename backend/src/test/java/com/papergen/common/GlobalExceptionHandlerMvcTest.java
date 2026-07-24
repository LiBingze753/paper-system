package com.papergen.common;

import com.papergen.entity.Paper;
import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerMvcTest {
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new FailureController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void businessErrorUsesItsHttpStatus() throws Exception {
        mockMvc.perform(get("/test/business"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.message").value("资源不存在"))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    void typeMismatchReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/test/number")
                        .queryParam("value", "not-a-number")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    void unexpectedErrorReturnsInternalServerError() throws Exception {
        mockMvc.perform(get("/test/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    void springOptimisticLockConflictReturnsConflictEnvelope() throws Exception {
        mockMvc.perform(get("/test/spring-optimistic-lock"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409))
                .andExpect(jsonPath("$.message").value("数据已被其他请求修改，请刷新后重试"))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    void jpaOptimisticLockConflictReturnsConflictEnvelope() throws Exception {
        mockMvc.perform(get("/test/jpa-optimistic-lock"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    void unrelatedDataIntegrityViolationIsNotMisreportedAsConflict() throws Exception {
        mockMvc.perform(get("/test/data-integrity"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @RestController
    @RequestMapping("/test")
    static class FailureController {
        @GetMapping("/business")
        void business() {
            throw new BizException(404, "资源不存在");
        }

        @GetMapping("/number")
        int number(@RequestParam int value) {
            return value;
        }

        @GetMapping("/unexpected")
        void unexpected() {
            throw new IllegalStateException("boom");
        }

        @GetMapping("/spring-optimistic-lock")
        void springOptimisticLock() {
            throw new ObjectOptimisticLockingFailureException(Paper.class, 1L);
        }

        @GetMapping("/jpa-optimistic-lock")
        void jpaOptimisticLock() {
            throw new OptimisticLockException("conflict");
        }

        @GetMapping("/data-integrity")
        void dataIntegrity() {
            throw new DataIntegrityViolationException("different constraint");
        }
    }
}

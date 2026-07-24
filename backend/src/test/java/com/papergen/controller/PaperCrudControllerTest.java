package com.papergen.controller;

import com.papergen.service.PaperCrudService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaperCrudControllerTest {
    @Test
    void exposesSafeTeacherChoicesAtFrozenPath() throws Exception {
        PaperCrudService service = mock(PaperCrudService.class);
        when(service.listTeachers()).thenReturn(List.of(Map.of("id", 88L, "name", "王老师")));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new PaperCrudController(service)).build();

        mvc.perform(get("/api/v1/papers/teachers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(88))
                .andExpect(jsonPath("$.data[0].name").value("王老师"))
                .andExpect(jsonPath("$.data[0].username").doesNotExist());

        verify(service).listTeachers();
    }
}

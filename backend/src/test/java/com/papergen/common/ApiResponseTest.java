package com.papergen.common;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApiResponseTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void successUsesStableEnvelope() throws Exception {
        ApiResponse<String> response = ApiResponse.ok("ready");

        assertThat(response.getCode()).isZero();
        assertThat(response.getMessage()).isEqualTo("success");
        assertThat(response.getData()).isEqualTo("ready");
    }

    @Test
    void nullDataIsStillSerialized() throws Exception {
        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsBytes(ApiResponse.ok()));

        assertThat(json.has("data")).isTrue();
        assertThat(json.get("data").isNull()).isTrue();
    }
}

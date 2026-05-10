package com.pragathi.gateway.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AiRequest(
        @NotBlank String content,
        @NotNull RequestType type,
        String context
) {
    public enum RequestType {
        GENERATE,
        SUMMARISE,
        BILLING_EXPLAIN
    }
}

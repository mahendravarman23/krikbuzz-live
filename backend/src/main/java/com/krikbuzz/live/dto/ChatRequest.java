package com.krikbuzz.live.dto;

import jakarta.validation.constraints.NotBlank;

public record ChatRequest(
        @NotBlank(message = "Message text is required")
        String text
) {
}

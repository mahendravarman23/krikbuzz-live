package com.krikbuzz.live.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for POST /api/matches/:id/ask.
 */
public record AskRequest(
        @NotBlank(message = "Question must not be blank")
        @Size(max = 300, message = "Question must not exceed 300 characters")
        String question
) {
}

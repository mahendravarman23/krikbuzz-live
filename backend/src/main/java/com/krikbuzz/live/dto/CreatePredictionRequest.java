package com.krikbuzz.live.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreatePredictionRequest(
        @NotNull(message = "Innings number is required")
        @Min(value = 1, message = "Innings must be 1 or 2")
        @Max(value = 2, message = "Innings must be 1 or 2")
        Integer innings,

        @NotNull(message = "Over number is required")
        @Min(value = 1, message = "Over must be at least 1")
        Integer over,

        @NotBlank(message = "Bucket is required")
        String bucket,

        Integer expectedCycle
) {
}

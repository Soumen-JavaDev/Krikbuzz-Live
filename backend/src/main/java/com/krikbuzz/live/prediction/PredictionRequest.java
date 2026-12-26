package com.krikbuzz.live.prediction;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record PredictionRequest(
        @Min(1) @Max(2) int innings,
        @Min(1) @Max(20) int over,
        @NotNull PredictionBucket bucket
) {
}

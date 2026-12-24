package com.krikbuzz.live.prediction;

import java.time.Instant;
import java.util.UUID;

public record PredictionRecordResponse(
        UUID id,
        int innings,
        int overNumber,
        PredictionBucket bucket,
        int points,
        PredictionStatus status,
        Instant createdAt
) {
    public static PredictionRecordResponse from(Prediction prediction) {
        return new PredictionRecordResponse(
                prediction.getId(),
                prediction.getInnings(),
                prediction.getOverNumber(),
                prediction.getBucket(),
                prediction.getPoints(),
                prediction.getStatus(),
                prediction.getCreatedAt()
        );
    }
}

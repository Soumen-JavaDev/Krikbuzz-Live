package com.krikbuzz.live.prediction;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum PredictionBucket {
    ZERO_TO_FIVE("0-5"),
    SIX_TO_TEN("6-10"),
    ELEVEN_PLUS("11+");

    private final String value;

    PredictionBucket(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }

    @JsonCreator
    public static PredictionBucket fromValue(String value) {
        if (value == null) return null;
        return switch (value.trim().toUpperCase()) {
            case "0-5", "ZERO_TO_FIVE" -> ZERO_TO_FIVE;
            case "6-10", "SIX_TO_TEN" -> SIX_TO_TEN;
            case "11+", "ELEVEN_PLUS" -> ELEVEN_PLUS;
            default -> throw new IllegalArgumentException("Invalid prediction bucket");
        };
    }
}

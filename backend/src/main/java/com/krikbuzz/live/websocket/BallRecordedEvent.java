package com.krikbuzz.live.websocket;

import com.krikbuzz.live.scoreboard.BallResponse;

public record BallRecordedEvent(String matchId, BallResponse ball) {
}

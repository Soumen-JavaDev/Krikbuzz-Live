package com.krikbuzz.live.ai;

import com.krikbuzz.live.scoreboard.BallResponse;

public record BallCommentaryEvent(String matchId, BallResponse ball) {
}

package com.krikbuzz.live.scoreboard;

import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.DismissalType;
import com.krikbuzz.live.ball.ExtraType;

import java.time.Instant;

public record BallResponse(
        String type,
        int seq,
        int innings,
        int overNumber,
        int ballNumber,
        int runs,
        int extras,
        ExtraType extraType,
        int totalRuns,
        boolean wicket,
        DismissalType dismissalType,
        String commentary,
        Instant createdAt
) {
    public static BallResponse from(Ball ball) {
        return new BallResponse(
                "ball",
                ball.getSeq(),
                ball.getInnings(),
                ball.getOverNumber(),
                ball.getBallNumber(),
                ball.getRuns(),
                ball.getExtras(),
                ball.getExtraType(),
                ball.getRuns() + ball.getExtras(),
                ball.isWicket(),
                ball.getDismissalType(),
                ball.getCommentary(),
                ball.getCreatedAt()
        );
    }
}

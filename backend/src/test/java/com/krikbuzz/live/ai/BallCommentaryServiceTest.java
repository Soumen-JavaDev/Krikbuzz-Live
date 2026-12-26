package com.krikbuzz.live.ai;

import com.krikbuzz.live.ball.DismissalType;
import com.krikbuzz.live.ball.ExtraType;
import com.krikbuzz.live.scoreboard.BallResponse;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class BallCommentaryServiceTest {

    @Test
    void buildsFactualFallbackCommentaryFromPersistedBallOnly() {
        BallResponse wicket = new BallResponse(
                "ball", 12, 1, 1, 2, 6, 0, 0, ExtraType.NONE, 0, true, DismissalType.CAUGHT,
                "Virat Kohli", "Pat Cummins", null, null, Instant.now()
        );

        String line = BallCommentaryService.buildFactualFallback(wicket);

        assertThat(line)
                .contains("2.6")
                .contains("Pat Cummins to Virat Kohli")
                .contains("WICKET!")
                .contains("caught");
    }

    @Test
    void buildsBoundaryFallbackCommentary() {
        BallResponse six = new BallResponse(
                "ball", 3, 1, 1, 1, 3, 6, 0, ExtraType.NONE, 6, false, null,
                "Rohit Sharma", "Mitchell Starc", null, null, Instant.now()
        );

        assertThat(BallCommentaryService.buildFactualFallback(six)).contains("SIX!");
    }
}

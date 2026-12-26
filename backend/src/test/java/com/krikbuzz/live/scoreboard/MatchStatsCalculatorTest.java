package com.krikbuzz.live.scoreboard;

import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.DismissalType;
import com.krikbuzz.live.ball.ExtraType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MatchStatsCalculatorTest {

    @Test
    void computesBatterAndBowlerStatsWithoutCreditingRunOutToBowler() {
        List<Ball> balls = List.of(
                new Ball("demo", 1, 1, 1, 1, 1, 4, 0, ExtraType.NONE, false, null, "Rohit Sharma", "Mitchell Starc"),
                new Ball("demo", 2, 1, 1, 1, 2, 0, 1, ExtraType.WIDE, false, null, "Rohit Sharma", "Mitchell Starc"),
                new Ball("demo", 3, 1, 1, 1, 2, 6, 0, ExtraType.NONE, false, null, "Virat Kohli", "Mitchell Starc"),
                new Ball("demo", 4, 1, 1, 1, 3, 0, 0, ExtraType.NONE, true, DismissalType.BOWLED, "Rohit Sharma", "Mitchell Starc"),
                new Ball("demo", 5, 1, 1, 1, 4, 0, 0, ExtraType.NONE, true, DismissalType.RUN_OUT, "Virat Kohli", "Mitchell Starc")
        );

        MatchStatsCalculator.InningsAggregate agg = MatchStatsCalculator.compute(balls);

        assertThat(agg.totalRuns()).isEqualTo(11);
        assertThat(agg.totalWickets()).isEqualTo(2);
        assertThat(agg.legalBalls()).isEqualTo(4);
        assertThat(agg.fours()).isEqualTo(1);
        assertThat(agg.sixes()).isEqualTo(1);
        assertThat(agg.wides()).isEqualTo(1);
        assertThat(agg.topScorer().name()).isEqualTo("Virat Kohli");
        assertThat(agg.topScorer().runs()).isEqualTo(6);
        assertThat(agg.topScorer().ballsFaced()).isEqualTo(2);
        assertThat(agg.topWicketTaker().name()).isEqualTo("Mitchell Starc");
        assertThat(agg.topWicketTaker().wickets()).isEqualTo(1);
        assertThat(agg.topWicketTaker().runsConceded()).isEqualTo(11);
    }
}

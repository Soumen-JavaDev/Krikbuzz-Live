package com.krikbuzz.live.scoreboard;

import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.ball.DismissalType;
import com.krikbuzz.live.ball.ExtraType;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.match.MatchStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class CricketScoringServiceTest {

    @Autowired
    private CricketScoringService scoringService;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private BallRepository ballRepository;

    @BeforeEach
    void setUp() {
        matchRepository.deleteAll();
        ballRepository.deleteAll();
        matchRepository.saveAndFlush(new Match("score-service-test", "Test XI vs Test XI", MatchStatus.LIVE));
    }

    @Test
    void persistsNormalFourAndSixAndUpdatesMatchTotals() {
        BallResponse four = scoringService.recordDelivery(
                "score-service-test",
                new DeliveryRequest(4, 0, ExtraType.NONE, false, null)
        );
        BallResponse six = scoringService.recordDelivery(
                "score-service-test",
                new DeliveryRequest(6, 0, ExtraType.NONE, false, null)
        );

        Match match = matchRepository.findById("score-service-test").orElseThrow();
        assertThat(four.seq()).isEqualTo(1);
        assertThat(six.seq()).isEqualTo(2);
        assertThat(match.getTotalRuns()).isEqualTo(10);
        assertThat(match.getLegalBalls()).isEqualTo(2);
        assertThat(ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc("score-service-test", 0)).hasSize(2);
    }

    @Test
    void wideAndNoBallDoNotAddLegalBallsButAddTotalRuns() {
        scoringService.recordDelivery(
                "score-service-test",
                new DeliveryRequest(0, 1, ExtraType.WIDE, false, null)
        );
        BallResponse noBall = scoringService.recordDelivery(
                "score-service-test",
                new DeliveryRequest(2, 1, ExtraType.NO_BALL, false, null)
        );

        Match match = matchRepository.findById("score-service-test").orElseThrow();
        assertThat(noBall.totalRuns()).isEqualTo(3);
        assertThat(match.getTotalRuns()).isEqualTo(4);
        assertThat(match.getLegalBalls()).isZero();
    }

    @Test
    void recordsByesLegByesAndWickets() {
        scoringService.recordDelivery(
                "score-service-test",
                new DeliveryRequest(0, 2, ExtraType.BYE, false, null)
        );
        scoringService.recordDelivery(
                "score-service-test",
                new DeliveryRequest(0, 1, ExtraType.LEG_BYE, false, null)
        );
        BallResponse wicket = scoringService.recordDelivery(
                "score-service-test",
                new DeliveryRequest(0, 0, ExtraType.NONE, true, DismissalType.BOWLED)
        );

        Match match = matchRepository.findById("score-service-test").orElseThrow();
        assertThat(wicket.wicket()).isTrue();
        assertThat(match.getTotalRuns()).isEqualTo(3);
        assertThat(match.getTotalWickets()).isEqualTo(1);
        assertThat(match.getLegalBalls()).isEqualTo(3);
    }

    @Test
    void rejectsInvalidExtraAndDismissalCombinations() {
        assertThatThrownBy(() -> scoringService.recordDelivery(
                "score-service-test",
                new DeliveryRequest(1, 1, ExtraType.WIDE, false, null)
        )).isInstanceOf(com.krikbuzz.live.exception.ApiException.class);

        assertThatThrownBy(() -> scoringService.recordDelivery(
                "score-service-test",
                new DeliveryRequest(0, 1, ExtraType.NO_BALL, true, DismissalType.BOWLED)
        )).isInstanceOf(com.krikbuzz.live.exception.ApiException.class);
    }

    @Test
    void completesOverAndAdvancesInningsAfterTwentyOvers() {
        for (int ball = 0; ball < 120; ball++) {
            scoringService.recordDelivery(
                    "score-service-test",
                    new DeliveryRequest(1, 0, ExtraType.NONE, false, null)
            );
        }

        Match match = matchRepository.findById("score-service-test").orElseThrow();
        assertThat(match.getCurrentInnings()).isEqualTo(2);
        assertThat(match.getTotalRuns()).isZero();
        assertThat(match.getLegalBalls()).isZero();
    }

    @Test
    void advancesInningsWhenTenWicketsFall() {
        for (int ball = 0; ball < 10; ball++) {
            scoringService.recordDelivery(
                    "score-service-test",
                    new DeliveryRequest(0, 0, ExtraType.NONE, true, DismissalType.BOWLED)
            );
        }

        Match match = matchRepository.findById("score-service-test").orElseThrow();
        assertThat(match.getCurrentInnings()).isEqualTo(2);
        assertThat(match.getTotalWickets()).isZero();
        assertThat(match.getLegalBalls()).isZero();
    }

    @Test
    void marksNonDemoMatchCompletedAfterSecondInningsEnds() {
        for (int ball = 0; ball < 20; ball++) {
            scoringService.recordDelivery(
                    "score-service-test",
                    new DeliveryRequest(0, 0, ExtraType.NONE, true, DismissalType.BOWLED)
            );
        }

        Match match = matchRepository.findById("score-service-test").orElseThrow();
        assertThat(match.getStatus()).isEqualTo(MatchStatus.COMPLETED);
    }

    @Test
    void loopsDemoMatchIntoNextCycleAfterSecondInningsEnds() {
        matchRepository.saveAndFlush(new Match("demo", "India vs Australia", MatchStatus.LIVE));
        for (int ball = 0; ball < 20; ball++) {
            scoringService.recordDelivery(
                    "demo",
                    new DeliveryRequest(0, 0, ExtraType.NONE, true, DismissalType.BOWLED)
            );
        }

        Match match = matchRepository.findById("demo").orElseThrow();
        assertThat(match.getStatus()).isEqualTo(MatchStatus.LIVE);
        assertThat(match.getCycle()).isEqualTo(2);
        assertThat(match.getCurrentInnings()).isEqualTo(1);
    }
}

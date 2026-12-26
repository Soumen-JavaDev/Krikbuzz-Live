package com.krikbuzz.live.prediction;

import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.match.MatchStatus;
import com.krikbuzz.live.scoreboard.CricketScoringService;
import com.krikbuzz.live.scoreboard.DeliveryRequest;
import com.krikbuzz.live.security.UserPrincipal;
import com.krikbuzz.live.user.Role;
import com.krikbuzz.live.user.User;
import com.krikbuzz.live.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class PredictionServiceIntegrationTest {

    private static final String MATCH_ID = "prediction-service-test";

    @Autowired
    private PredictionService predictionService;
    @Autowired
    private PredictionRepository predictionRepository;
    @Autowired
    private MatchRepository matchRepository;
    @Autowired
    private BallRepository ballRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private CricketScoringService scoringService;

    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        predictionRepository.deleteAll();
        ballRepository.deleteAll();
        matchRepository.deleteAll();

        User user = userRepository.saveAndFlush(new User(
                "Prediction Fan",
                "prediction-" + UUID.randomUUID() + "@krikbuzz.test",
                "test-password-hash",
                Role.FAN
        ));
        principal = UserPrincipal.from(user);
        matchRepository.saveAndFlush(new Match(MATCH_ID, "Test XI vs Test XI", MatchStatus.LIVE));
    }

    @Test
    void scoresCorrectAndAdjacentRunBucketsAfterTheOverCompletes() {
        predictionService.submit(
                MATCH_ID,
                new PredictionRequest(1, 1, PredictionBucket.SIX_TO_TEN),
                principal
        );
        User adjacentUser = userRepository.saveAndFlush(new User(
                "Adjacent Fan",
                "adjacent-" + UUID.randomUUID() + "@krikbuzz.test",
                "test-password-hash",
                Role.FAN
        ));
        predictionService.submit(
                MATCH_ID,
                new PredictionRequest(1, 1, PredictionBucket.ZERO_TO_FIVE),
                UserPrincipal.from(adjacentUser)
        );

        for (int ball = 0; ball < 6; ball++) {
            scoringService.recordDelivery(MATCH_ID, new DeliveryRequest(1, 0, null, false, null));
        }

        var correctPrediction = predictionRepository.findByMatchIdAndUserIdAndInningsAndOverNumber(
                MATCH_ID, principal.getId(), 1, 1
        ).orElseThrow();
        var adjacentPrediction = predictionRepository.findByMatchIdAndUserIdAndInningsAndOverNumber(
                MATCH_ID, adjacentUser.getId(), 1, 1
        ).orElseThrow();

        assertThat(correctPrediction.getStatus()).isEqualTo(PredictionStatus.SCORED);
        assertThat(correctPrediction.getPoints()).isEqualTo(10);
        assertThat(adjacentPrediction.getStatus()).isEqualTo(PredictionStatus.SCORED);
        assertThat(adjacentPrediction.getPoints()).isEqualTo(3);
    }

    @Test
    void locksPredictionsOnceAnyDeliveryInTheOverIsRecorded() {
        scoringService.recordDelivery(MATCH_ID, new DeliveryRequest(0, 0, null, false, null));

        assertThatThrownBy(() -> predictionService.submit(
                MATCH_ID,
                new PredictionRequest(1, 1, PredictionBucket.ZERO_TO_FIVE),
                principal
        ))
                .isInstanceOf(com.krikbuzz.live.exception.ApiException.class)
                .hasMessage("Prediction is locked because the over has started");
    }

    @Test
    void scoresAnOverWhenTheInningsEndsBeforeSixLegalBalls() {
        for (int ball = 0; ball < 6; ball++) {
            scoringService.recordDelivery(MATCH_ID, new DeliveryRequest(0, 0, null, true,
                    com.krikbuzz.live.ball.DismissalType.BOWLED));
        }
        predictionService.submit(
                MATCH_ID,
                new PredictionRequest(1, 2, PredictionBucket.ZERO_TO_FIVE),
                principal
        );

        for (int wicket = 0; wicket < 4; wicket++) {
            scoringService.recordDelivery(MATCH_ID, new DeliveryRequest(0, 0, null, true,
                    com.krikbuzz.live.ball.DismissalType.BOWLED));
        }

        var prediction = predictionRepository.findByMatchIdAndUserIdAndInningsAndOverNumber(
                MATCH_ID, principal.getId(), 1, 2
        ).orElseThrow();
        assertThat(prediction.getStatus()).isEqualTo(PredictionStatus.SCORED);
        assertThat(prediction.getPoints()).isEqualTo(10);
    }
}

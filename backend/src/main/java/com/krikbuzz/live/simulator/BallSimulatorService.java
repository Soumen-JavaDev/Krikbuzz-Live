package com.krikbuzz.live.simulator;

import com.krikbuzz.live.ball.DismissalType;
import com.krikbuzz.live.ball.ExtraType;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.match.MatchStatus;
import com.krikbuzz.live.scoreboard.BallResponse;
import com.krikbuzz.live.scoreboard.CricketScoringService;
import com.krikbuzz.live.scoreboard.DeliveryRequest;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.concurrent.ThreadLocalRandom;

@Service
public class BallSimulatorService implements ApplicationRunner {

    public static final String DEMO_MATCH_ID = "demo";

    private final MatchRepository matchRepository;
    private final CricketScoringService cricketScoringService;
    private final Object simulationLock = new Object();

    public BallSimulatorService(
            MatchRepository matchRepository,
            CricketScoringService cricketScoringService
    ) {
        this.matchRepository = matchRepository;
        this.cricketScoringService = cricketScoringService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!matchRepository.existsById(DEMO_MATCH_ID)) {
            matchRepository.save(new Match(DEMO_MATCH_ID, "India vs Australia", MatchStatus.LIVE));
        }
    }

    @Scheduled(fixedRate = 3000)
    public void scheduledDelivery() {
        if (matchRepository.existsById(DEMO_MATCH_ID)) {
            simulateOne(DEMO_MATCH_ID);
        }
    }

    public BallResponse simulateOne(String matchId) {
        synchronized (simulationLock) {
            DeliveryRequest request = generateDelivery();
            return cricketScoringService.recordDelivery(matchId, request);
        }
    }

    public DeliveryRequest generateDelivery() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int roll = random.nextInt(100);

        if (roll < 55) {
            int[] normalRuns = {0, 1, 2, 3, 4, 6};
            int value = normalRuns[random.nextInt(normalRuns.length)];
            boolean wicket = random.nextInt(100) < 3;
            DismissalType dismissal = wicket ? randomDismissal(false) : null;
            return new DeliveryRequest(value, 0, ExtraType.NONE, wicket, dismissal);
        }
        if (roll < 68) {
            return new DeliveryRequest(0, 1, ExtraType.WIDE, false, null);
        }
        if (roll < 78) {
            int batterRuns = random.nextInt(4);
            boolean wicket = random.nextInt(100) < 5;
            DismissalType dismissal = wicket ? randomDismissal(true) : null;
            return new DeliveryRequest(batterRuns, 1, ExtraType.NO_BALL, wicket, dismissal);
        }
        if (roll < 88) {
            return new DeliveryRequest(0, random.nextInt(1, 5), ExtraType.BYE, false, null);
        }
        if (roll < 96) {
            return new DeliveryRequest(0, random.nextInt(1, 5), ExtraType.LEG_BYE, false, null);
        }

        DismissalType dismissal = randomDismissal(false);
        return new DeliveryRequest(0, 0, ExtraType.NONE, true, dismissal);
    }

    private DismissalType randomDismissal(boolean noBallOrExtra) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        DismissalType[] dismissals = noBallOrExtra
                ? new DismissalType[]{DismissalType.RUN_OUT}
                : DismissalType.values();
        return dismissals[random.nextInt(dismissals.length)];
    }
}

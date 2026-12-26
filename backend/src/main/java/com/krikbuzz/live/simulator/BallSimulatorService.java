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

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class BallSimulatorService implements ApplicationRunner {

    public static final String DEMO_MATCH_ID = "demo";

    private static final List<String> INDIA_BATTERS = List.of(
            "Rohit Sharma", "Yashasvi Jaiswal", "Virat Kohli", "Suryakumar Yadav",
            "Rishabh Pant", "Hardik Pandya", "Ravindra Jadeja", "Axar Patel",
            "Kuldeep Yadav", "Jasprit Bumrah", "Mohammed Siraj"
    );

    private static final List<String> AUSTRALIA_BATTERS = List.of(
            "Travis Head", "Mitchell Marsh", "Steve Smith", "Marnus Labuschagne",
            "Glenn Maxwell", "Josh Inglis", "Marcus Stoinis", "Pat Cummins",
            "Mitchell Starc", "Adam Zampa", "Josh Hazlewood"
    );

    private static final List<String> INDIA_BOWLERS = List.of(
            "Jasprit Bumrah", "Mohammed Siraj", "Hardik Pandya", "Ravindra Jadeja", "Kuldeep Yadav", "Axar Patel"
    );

    private static final List<String> AUSTRALIA_BOWLERS = List.of(
            "Mitchell Starc", "Pat Cummins", "Josh Hazlewood", "Adam Zampa", "Marcus Stoinis", "Glenn Maxwell"
    );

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
            Match match = matchRepository.findById(matchId).orElse(null);
            String batter = null;
            String bowler = null;
            if (match != null) {
                boolean firstInnings = match.getCurrentInnings() == 1;
                List<String> batters = firstInnings ? INDIA_BATTERS : AUSTRALIA_BATTERS;
                List<String> bowlers = firstInnings ? AUSTRALIA_BOWLERS : INDIA_BOWLERS;
                int wicketOffset = Math.min(match.getTotalWickets(), batters.size() - 2);
                int strikeSwap = (match.getLegalBalls() + match.getTotalRuns()) % 2;
                batter = batters.get(Math.min(wicketOffset + strikeSwap, batters.size() - 1));
                int overIndex = match.getLegalBalls() / 6;
                bowler = bowlers.get(overIndex % bowlers.size());
            }
            DeliveryRequest request = generateDelivery(batter, bowler);
            return cricketScoringService.recordDelivery(matchId, request);
        }
    }

    public DeliveryRequest generateDelivery() {
        return generateDelivery(null, null);
    }

    public DeliveryRequest generateDelivery(String batterName, String bowlerName) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int roll = random.nextInt(100);

        if (roll < 55) {
            int[] normalRuns = {0, 1, 2, 3, 4, 6};
            int value = normalRuns[random.nextInt(normalRuns.length)];
            boolean wicket = random.nextInt(100) < 3;
            DismissalType dismissal = wicket ? randomDismissal(false) : null;
            return new DeliveryRequest(value, 0, ExtraType.NONE, wicket, dismissal, batterName, bowlerName);
        }
        if (roll < 68) {
            return new DeliveryRequest(0, 1, ExtraType.WIDE, false, null, batterName, bowlerName);
        }
        if (roll < 78) {
            int batterRuns = random.nextInt(4);
            boolean wicket = random.nextInt(100) < 5;
            DismissalType dismissal = wicket ? randomDismissal(true) : null;
            return new DeliveryRequest(batterRuns, 1, ExtraType.NO_BALL, wicket, dismissal, batterName, bowlerName);
        }
        if (roll < 88) {
            return new DeliveryRequest(0, random.nextInt(1, 5), ExtraType.BYE, false, null, batterName, bowlerName);
        }
        if (roll < 96) {
            return new DeliveryRequest(0, random.nextInt(1, 5), ExtraType.LEG_BYE, false, null, batterName, bowlerName);
        }

        DismissalType dismissal = randomDismissal(false);
        return new DeliveryRequest(0, 0, ExtraType.NONE, true, dismissal, batterName, bowlerName);
    }

    private DismissalType randomDismissal(boolean noBallOrExtra) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        DismissalType[] dismissals = noBallOrExtra
                ? new DismissalType[]{DismissalType.RUN_OUT}
                : DismissalType.values();
        return dismissals[random.nextInt(dismissals.length)];
    }
}

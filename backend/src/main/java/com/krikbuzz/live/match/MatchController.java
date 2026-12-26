package com.krikbuzz.live.match;

import com.krikbuzz.live.ai.InningsSummaryRepository;
import com.krikbuzz.live.ai.InningsSummaryResponse;
import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.scoreboard.BallResponse;
import com.krikbuzz.live.scoreboard.MatchStatsCalculator;
import com.krikbuzz.live.scoreboard.MatchSummaryResponse;
import com.krikbuzz.live.simulator.BallSimulatorService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final BallSimulatorService ballSimulatorService;
    private final InningsSummaryRepository summaryRepository;

    public MatchController(
            MatchRepository matchRepository,
            BallRepository ballRepository,
            BallSimulatorService ballSimulatorService,
            InningsSummaryRepository summaryRepository
    ) {
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.ballSimulatorService = ballSimulatorService;
        this.summaryRepository = summaryRepository;
    }

    @GetMapping
    public List<MatchSummaryResponse> matches() {
        return matchRepository.findAll().stream()
                .map(this::toEnrichedSummary)
                .toList();
    }

    @GetMapping("/{id}")
    public MatchSummaryResponse match(@PathVariable String id) {
        Match match = matchRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found"));
        return toEnrichedSummary(match);
    }

    @GetMapping("/{id}/balls")
    public Map<String, List<BallResponse>> balls(
            @PathVariable String id,
            @RequestParam(name = "since", defaultValue = "0") int since
    ) {
        if (!matchRepository.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match not found");
        }
        if (since < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "since must not be negative");
        }
        List<BallResponse> balls = ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(id, since)
                .stream()
                .map(BallResponse::from)
                .toList();
        return Map.of("balls", balls);
    }

    @GetMapping("/{id}/scorecard")
    public MatchStatsCalculator.InningsAggregate scorecard(@PathVariable String id) {
        Match match = matchRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found"));
        List<Ball> balls = ballRepository.findByMatchIdAndCycleAndInningsOrderBySeqAsc(
                id, match.getCycle(), match.getCurrentInnings()
        );
        return MatchStatsCalculator.compute(balls);
    }

    @GetMapping("/{id}/summaries")
    public List<InningsSummaryResponse> summaries(@PathVariable String id) {
        if (!matchRepository.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match not found");
        }
        return summaryRepository.findTop6ByMatchIdOrderByCreatedAtDesc(id).stream()
                .map(InningsSummaryResponse::from)
                .toList();
    }

    @PostMapping("/{id}/simulate")
    public BallResponse simulate(@PathVariable String id) {
        return ballSimulatorService.simulateOne(id);
    }

    private MatchSummaryResponse toEnrichedSummary(Match match) {
        List<Ball> currentInningsBalls = ballRepository.findByMatchIdAndCycleAndInningsOrderBySeqAsc(
                match.getId(), match.getCycle(), match.getCurrentInnings()
        );
        MatchStatsCalculator.InningsAggregate agg = MatchStatsCalculator.compute(currentInningsBalls);
        int currentOver = (match.getLegalBalls() / 6) + 1;
        boolean currentOverStarted = !ballRepository.findByMatchIdAndCycleAndInningsAndOverNumber(
                match.getId(), match.getCycle(), match.getCurrentInnings(), currentOver
        ).isEmpty();
        return new MatchSummaryResponse(
                match.getId(),
                match.getName(),
                match.getStatus(),
                match.getCycle(),
                match.getCurrentInnings(),
                match.getTotalRuns(),
                match.getTotalWickets(),
                match.getLegalBalls(),
                match.getFirstInningsRuns(),
                match.getFirstInningsWickets(),
                currentOverStarted,
                agg.lastBatter(),
                agg.lastBowler(),
                agg.fours(),
                agg.sixes(),
                agg.extrasTotal()
        );
    }
}

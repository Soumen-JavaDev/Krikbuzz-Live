package com.krikbuzz.live.match;

import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.scoreboard.BallResponse;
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

    public MatchController(
            MatchRepository matchRepository,
            BallRepository ballRepository,
            BallSimulatorService ballSimulatorService
    ) {
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.ballSimulatorService = ballSimulatorService;
    }

    @GetMapping
    public List<MatchSummaryResponse> matches() {
        return matchRepository.findAll().stream()
                .map(MatchSummaryResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public MatchSummaryResponse match(@PathVariable String id) {
        Match match = matchRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found"));
        return MatchSummaryResponse.from(match);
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

    @PostMapping("/{id}/simulate")
    public BallResponse simulate(@PathVariable String id) {
        return ballSimulatorService.simulateOne(id);
    }
}

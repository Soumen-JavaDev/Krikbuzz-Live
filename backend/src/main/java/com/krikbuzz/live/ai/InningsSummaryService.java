package com.krikbuzz.live.ai;

import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.scoreboard.MatchStatsCalculator;
import com.krikbuzz.live.websocket.LiveBallHub;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Arrays;
import java.util.List;

@Component
public class InningsSummaryService {

    private static final Logger LOGGER = LoggerFactory.getLogger(InningsSummaryService.class);

    private final GeminiClient geminiClient;
    private final BallRepository ballRepository;
    private final InningsSummaryRepository summaryRepository;
    private final LiveBallHub liveBallHub;

    public InningsSummaryService(
            GeminiClient geminiClient,
            BallRepository ballRepository,
            InningsSummaryRepository summaryRepository,
            LiveBallHub liveBallHub
    ) {
        this.geminiClient = geminiClient;
        this.ballRepository = ballRepository;
        this.summaryRepository = summaryRepository;
        this.liveBallHub = liveBallHub;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInningsCompleted(InningsCompletedEvent event) {
        if (summaryRepository.findByMatchIdAndCycleAndInnings(event.matchId(), event.cycle(), event.innings()).isPresent()) {
            return;
        }
        List<Ball> balls = ballRepository.findByMatchIdAndCycleAndInningsOrderBySeqAsc(
                event.matchId(), event.cycle(), event.innings()
        );
        MatchStatsCalculator.InningsAggregate agg = MatchStatsCalculator.compute(balls);

        List<String> fallbackHighlights = buildFallbackHighlights(event, agg);
        List<String> highlights = fallbackHighlights;
        String source = "FALLBACK";

        if (geminiClient.isConfigured()) {
            try {
                String prompt = buildPrompt(event, agg);
                String text = geminiClient.generateText(
                        """
                        Write exactly 3 concise factual highlights for a completed cricket innings.
                        Output 3 lines only, each starting with "- " and at most 20 words.
                        Use ONLY numbers and names present in the supplied stats. Do not invent facts.
                        """,
                        prompt,
                        180
                );
                List<String> parsed = Arrays.stream(text.split("\\r?\\n"))
                        .map(line -> line.replaceFirst("^[-*•\\d.)\\s]+", "").trim())
                        .filter(line -> !line.isBlank())
                        .limit(3)
                        .toList();
                if (parsed.size() == 3) {
                    highlights = parsed;
                    source = "AI";
                }
            } catch (RuntimeException exception) {
                LOGGER.warn("Falling back to deterministic innings summary for {} cycle {} innings {}",
                        event.matchId(), event.cycle(), event.innings(), exception);
            }
        }

        InningsSummaryEntity entity = new InningsSummaryEntity(
                event.matchId(),
                event.cycle(),
                event.innings(),
                event.totalRuns(),
                event.totalWickets(),
                event.legalBalls(),
                truncate(highlights.get(0), 400),
                truncate(highlights.get(1), 400),
                truncate(highlights.get(2), 400),
                source
        );
        InningsSummaryEntity saved = summaryRepository.save(entity);
        liveBallHub.broadcastInningsSummary(event.matchId(), InningsSummaryResponse.from(saved));
    }

    private List<String> buildFallbackHighlights(
            InningsCompletedEvent event,
            MatchStatsCalculator.InningsAggregate agg
    ) {
        String h1 = "Innings %d finished at %d/%d in %s overs (run rate %s).".formatted(
                event.innings(), event.totalRuns(), event.totalWickets(), agg.oversText(), agg.runRateText()
        );
        MatchStatsCalculator.BatterStat topScorer = agg.topScorer();
        String h2 = topScorer != null
                ? "Top scorer: %s with %d runs off %d balls (%d four%s, %d six%s).".formatted(
                topScorer.name(), topScorer.runs(), topScorer.ballsFaced(),
                topScorer.fours(), topScorer.fours() == 1 ? "" : "s",
                topScorer.sixes(), topScorer.sixes() == 1 ? "" : "es")
                : "Total boundaries: %d four%s and %d six%s with %d extras.".formatted(
                agg.fours(), agg.fours() == 1 ? "" : "s",
                agg.sixes(), agg.sixes() == 1 ? "" : "es",
                agg.extrasTotal());
        MatchStatsCalculator.BowlerStat topBowler = agg.topWicketTaker();
        String h3 = topBowler != null && topBowler.wickets() > 0
                ? "Best bowler: %s took %d wicket%s conceding %d runs in %s overs.".formatted(
                topBowler.name(), topBowler.wickets(), topBowler.wickets() == 1 ? "" : "s",
                topBowler.runsConceded(), topBowler.overs())
                : "Extras contributed %d runs (%d wides, %d no-balls, %d byes, %d leg-byes).".formatted(
                agg.extrasTotal(), agg.wides(), agg.noBalls(), agg.byes(), agg.legByes());
        return List.of(h1, h2, h3);
    }

    private String buildPrompt(InningsCompletedEvent event, MatchStatsCalculator.InningsAggregate agg) {
        MatchStatsCalculator.BatterStat topBatter = agg.topScorer();
        MatchStatsCalculator.BowlerStat topBowler = agg.topWicketTaker();
        return """
                Match: %s
                Innings: %d
                Score: %d/%d in %s overs (run rate %s)
                Fours: %d, Sixes: %d, Extras: %d
                Top batter: %s
                Top bowler: %s
                """.formatted(
                event.matchName(),
                event.innings(),
                event.totalRuns(),
                event.totalWickets(),
                agg.oversText(),
                agg.runRateText(),
                agg.fours(),
                agg.sixes(),
                agg.extrasTotal(),
                topBatter == null ? "N/A" : "%s (%d off %d)".formatted(topBatter.name(), topBatter.runs(), topBatter.ballsFaced()),
                topBowler == null ? "N/A" : "%s (%d/%d in %s)".formatted(topBowler.name(), topBowler.wickets(), topBowler.runsConceded(), topBowler.overs())
        );
    }

    private String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 3) + "...";
    }
}

package com.krikbuzz.live.scoreboard;

import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.ExtraType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class MatchStatsCalculator {

    private MatchStatsCalculator() {
    }

    public record BatterStat(String name, int runs, int ballsFaced, int fours, int sixes, boolean out) {
        public double strikeRate() {
            return ballsFaced == 0 ? 0.0 : (runs * 100.0) / ballsFaced;
        }
    }

    public record BowlerStat(String name, int wickets, int runsConceded, int legalBalls) {
        public String overs() {
            return (legalBalls / 6) + "." + (legalBalls % 6);
        }

        public double economy() {
            return legalBalls == 0 ? 0.0 : (runsConceded * 6.0) / legalBalls;
        }
    }

    public record InningsAggregate(
            int totalRuns,
            int totalWickets,
            int legalBalls,
            int fours,
            int sixes,
            int extrasTotal,
            int wides,
            int noBalls,
            int byes,
            int legByes,
            List<BatterStat> batters,
            List<BowlerStat> bowlers,
            String lastBatter,
            String lastBowler
    ) {
        public BatterStat topScorer() {
            return batters.stream()
                    .max(Comparator.comparingInt(BatterStat::runs)
                            .thenComparingInt(b -> -b.ballsFaced())
                            .thenComparing(BatterStat::name))
                    .orElse(null);
        }

        public BowlerStat topWicketTaker() {
            return bowlers.stream()
                    .max(Comparator.comparingInt(BowlerStat::wickets)
                            .thenComparingInt(b -> -b.runsConceded())
                            .thenComparing(BowlerStat::name))
                    .orElse(null);
        }

        public String oversText() {
            return (legalBalls / 6) + "." + (legalBalls % 6);
        }

        public String runRateText() {
            return legalBalls == 0
                    ? "0.00"
                    : String.format(Locale.ROOT, "%.2f", (totalRuns * 6.0) / legalBalls);
        }
    }

    public static InningsAggregate compute(List<Ball> balls) {
        int totalRuns = 0;
        int totalWickets = 0;
        int legalBalls = 0;
        int fours = 0;
        int sixes = 0;
        int extrasTotal = 0;
        int wides = 0;
        int noBalls = 0;
        int byes = 0;
        int legByes = 0;
        String lastBatter = null;
        String lastBowler = null;

        Map<String, int[]> batterMap = new LinkedHashMap<>();
        Map<String, boolean[]> batterOut = new LinkedHashMap<>();
        Map<String, int[]> bowlerMap = new LinkedHashMap<>();

        for (Ball ball : balls) {
            totalRuns += ball.getRuns() + ball.getExtras();
            extrasTotal += ball.getExtras();
            if (ball.isWicket()) {
                totalWickets++;
            }
            if (ball.isLegalBall()) {
                legalBalls++;
            }
            if (ball.getRuns() == 4) {
                fours++;
            } else if (ball.getRuns() == 6) {
                sixes++;
            }
            if (ball.getExtraType() == ExtraType.WIDE) {
                wides += ball.getExtras();
            } else if (ball.getExtraType() == ExtraType.NO_BALL) {
                noBalls += ball.getExtras();
            } else if (ball.getExtraType() == ExtraType.BYE) {
                byes += ball.getExtras();
            } else if (ball.getExtraType() == ExtraType.LEG_BYE) {
                legByes += ball.getExtras();
            }

            if (ball.getBatterName() != null && !ball.getBatterName().isBlank()) {
                String batter = ball.getBatterName();
                lastBatter = batter;
                int[] stats = batterMap.computeIfAbsent(batter, ignored -> new int[4]);
                stats[0] += ball.getRuns();
                if (ball.getExtraType() != ExtraType.WIDE) {
                    stats[1] += 1;
                }
                if (ball.getRuns() == 4) {
                    stats[2] += 1;
                } else if (ball.getRuns() == 6) {
                    stats[3] += 1;
                }
                boolean[] outFlag = batterOut.computeIfAbsent(batter, ignored -> new boolean[1]);
                if (ball.isWicket()) {
                    outFlag[0] = true;
                }
            }

            if (ball.getBowlerName() != null && !ball.getBowlerName().isBlank()) {
                String bowler = ball.getBowlerName();
                lastBowler = bowler;
                int[] stats = bowlerMap.computeIfAbsent(bowler, ignored -> new int[3]);
                if (ball.isWicket() && ball.getDismissalType() != com.krikbuzz.live.ball.DismissalType.RUN_OUT) {
                    stats[0] += 1;
                }
                if (ball.getExtraType() != ExtraType.BYE && ball.getExtraType() != ExtraType.LEG_BYE) {
                    stats[1] += ball.getRuns() + ball.getExtras();
                }
                if (ball.isLegalBall()) {
                    stats[2] += 1;
                }
            }
        }

        List<BatterStat> batters = new ArrayList<>();
        for (Map.Entry<String, int[]> entry : batterMap.entrySet()) {
            int[] s = entry.getValue();
            batters.add(new BatterStat(entry.getKey(), s[0], s[1], s[2], s[3],
                    batterOut.getOrDefault(entry.getKey(), new boolean[1])[0]));
        }
        batters.sort(Comparator.comparingInt(BatterStat::runs).reversed()
                .thenComparingInt(BatterStat::ballsFaced)
                .thenComparing(BatterStat::name));

        List<BowlerStat> bowlers = new ArrayList<>();
        for (Map.Entry<String, int[]> entry : bowlerMap.entrySet()) {
            int[] s = entry.getValue();
            bowlers.add(new BowlerStat(entry.getKey(), s[0], s[1], s[2]));
        }
        bowlers.sort(Comparator.comparingInt(BowlerStat::wickets).reversed()
                .thenComparingInt(BowlerStat::runsConceded)
                .thenComparing(BowlerStat::name));

        return new InningsAggregate(
                totalRuns,
                totalWickets,
                legalBalls,
                fours,
                sixes,
                extrasTotal,
                wides,
                noBalls,
                byes,
                legByes,
                batters,
                bowlers,
                lastBatter,
                lastBowler
        );
    }
}

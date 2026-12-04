package ch.scoutlab.analytics;

import ch.scoutlab.domain.PlayerMatchStat;
import ch.scoutlab.domain.StatBlock;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Agrege des statistiques de match en une {@link StatLine}.
 */
public final class StatsCalculator {

    private StatsCalculator() {
    }

    public static StatLine aggregate(Collection<PlayerMatchStat> matches, int lowSampleMinutes) {
        int minutes = 0;
        int[] totals = new int[Metric.values().length];
        int dribblesAttempted = 0, dribblesSuccess = 0;
        double weightedAccuracy = 0;
        int passesWithAccuracy = 0;
        double ratingSum = 0;
        int ratedMatches = 0;

        for (PlayerMatchStat m : matches) {
            StatBlock s = m.getStats();
            minutes += s.getMinutes();
            for (Metric metric : Metric.values()) {
                totals[metric.ordinal()] += metric.count(s);
            }
            dribblesAttempted += s.getDribblesAttempted();
            dribblesSuccess += s.getDribblesSuccess();
            if (m.getPassAccuracy() != null && s.getPasses() > 0) {
                weightedAccuracy += m.getPassAccuracy() * (double) s.getPasses();
                passesWithAccuracy += s.getPasses();
            }
            if (m.getRating() != null) {
                ratingSum += m.getRating();
                ratedMatches++;
            }
        }

        Map<String, Double> per90 = new LinkedHashMap<>();
        for (Metric metric : Metric.values()) {
            per90.put(metric.key(), round(Metric.per90(totals[metric.ordinal()], minutes)));
        }

        return new StatLine(
                matches.size(),
                minutes,
                per90,
                passesWithAccuracy == 0 ? null : round(weightedAccuracy / passesWithAccuracy),
                dribblesAttempted == 0 ? null : round(100.0 * dribblesSuccess / dribblesAttempted),
                ratedMatches == 0 ? null : round(ratingSum / ratedMatches),
                minutes < lowSampleMinutes);
    }

    static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}

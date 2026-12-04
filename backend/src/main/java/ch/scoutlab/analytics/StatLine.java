package ch.scoutlab.analytics;

import java.util.Map;

/**
 * Resume des performances d'un joueur sur un ensemble de matchs.
 *
 * @param per90              chaque {@link Metric#key()} ramene a 90 minutes
 * @param passAccuracy       precision des passes en %, ponderee par le nombre de passes
 * @param dribbleSuccessRate % de dribbles reussis
 * @param avgRating          note moyenne des matchs
 * @param lowSample          vrai si trop peu de minutes pour tirer des conclusions
 */
public record StatLine(
        int matches,
        int minutes,
        Map<String, Double> per90,
        Double passAccuracy,
        Double dribbleSuccessRate,
        Double avgRating,
        boolean lowSample) {
}

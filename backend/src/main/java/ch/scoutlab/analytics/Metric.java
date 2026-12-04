package ch.scoutlab.analytics;

import ch.scoutlab.domain.CountingStats;

import java.util.function.ToIntFunction;

/**
 * Indicateurs compares, tous exprimes "par 90 minutes" pour etre equitables
 * entre un titulaire et un joueur qui entre souvent en cours de match.
 */
public enum Metric {
    GOALS("goals", CountingStats::getGoals),
    ASSISTS("assists", CountingStats::getAssists),
    SHOTS("shots", CountingStats::getShots),
    SHOTS_ON("shotsOn", CountingStats::getShotsOn),
    KEY_PASSES("keyPasses", CountingStats::getKeyPasses),
    PASSES("passes", CountingStats::getPasses),
    DRIBBLES("dribbles", CountingStats::getDribblesSuccess),
    TACKLES("tackles", CountingStats::getTackles),
    INTERCEPTIONS("interceptions", CountingStats::getInterceptions),
    DUELS_WON("duelsWon", CountingStats::getDuelsWon),
    FOULS_DRAWN("foulsDrawn", CountingStats::getFoulsDrawn),
    PENALTIES_WON("penaltiesWon", CountingStats::getPenaltiesWon),
    /** Implication decisive : buts + passes decisives + penaltys obtenus. */
    DECISIVE("decisive", s -> s.getGoals() + s.getAssists() + s.getPenaltiesWon());

    private final String key;
    private final ToIntFunction<CountingStats> extractor;

    Metric(String key, ToIntFunction<CountingStats> extractor) {
        this.key = key;
        this.extractor = extractor;
    }

    public String key() {
        return key;
    }

    public int count(CountingStats stats) {
        return extractor.applyAsInt(stats);
    }

    /** Valeur ramenee a 90 minutes (0 si le joueur n'a pas joue). */
    public double per90(CountingStats stats) {
        return per90(count(stats), stats.getMinutes());
    }

    public static double per90(int count, int minutes) {
        return minutes <= 0 ? 0.0 : count * 90.0 / minutes;
    }
}

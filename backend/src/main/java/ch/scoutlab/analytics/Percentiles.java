package ch.scoutlab.analytics;

import java.util.Collection;

public final class Percentiles {

    private Percentiles() {
    }

    /**
     * Rang percentile (0-100) d'une valeur dans une population :
     * % de joueurs strictement en dessous + la moitie des ex aequo.
     */
    public static int of(double value, Collection<Double> population) {
        if (population.isEmpty()) return 50;
        long below = population.stream().filter(v -> v < value).count();
        long equal = population.stream().filter(v -> v == value).count();
        return (int) Math.round(100.0 * (below + equal / 2.0) / population.size());
    }
}

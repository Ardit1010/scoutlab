package ch.scoutlab.analytics;

import java.util.Locale;

/**
 * Tour a elimination directe qui fait d'un match un "grand moment", quel que soit l'adversaire.
 */
public enum Stage {
    QUARTER("Quart de finale"), SEMI("Demi-finale"), FINAL("Finale");

    private final String label;

    Stage(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /**
     * Lit le libelle du tour (API-Football : "Quarter-finals", "Semi-finals", "Final" ;
     * ou en francais). Attention : "8th Finals" (= huitiemes) n'est PAS une finale.
     */
    public static Stage of(String round) {
        if (round == null) return null;
        String r = round.toLowerCase(Locale.ROOT).trim();
        // Format PitchAPI : "1/4" = quart, "1/2" = demi
        if (r.equals("1/4")) return QUARTER;
        if (r.equals("1/2")) return SEMI;
        if (r.contains("quarter") || r.contains("quart")) return QUARTER;
        if (r.contains("semi") || r.contains("demi")) return SEMI;
        // Uniquement "Final" / "Finale" seul (eventuellement precede de "xxx - ")
        String last = r.contains(" - ") ? r.substring(r.lastIndexOf(" - ") + 3) : r;
        if (last.equals("final") || last.equals("finale") || last.equals("finals")) return FINAL;
        return null;
    }
}

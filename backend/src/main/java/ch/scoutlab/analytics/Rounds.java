package ch.scoutlab.analytics;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Traduit le tour d'une competition ("Semi-finals", "Round of 16", "Regular Season - 12"...)
 * en libelle lisible : "Demi-finale", "Huitieme de finale", "Championnat · J12"...
 */
public final class Rounds {

    private static final Pattern NUMBER = Pattern.compile("(\\d+)\\s*$");

    private Rounds() {
    }

    /** Tour regroupe pour les filtres : toutes les journees de championnat deviennent "Championnat". */
    public static String group(String round) {
        String l = label(round);
        return l.startsWith("Championnat") ? "Championnat" : l.isBlank() ? "Autre" : l;
    }

    public static String label(String round) {
        if (round == null || round.isBlank()) return "";
        Stage stage = Stage.of(round);
        if (stage != null) return stage.label();
        String r = round.toLowerCase(Locale.ROOT).trim();
        // PitchAPI : une journee de championnat est un simple numero ("23")
        if (r.matches("^\\d+$")) return "Championnat · J" + r;
        if (r.contains("round of 16") || r.contains("8th finals") || r.contains("1/8")) return "Huitieme de finale";
        if (r.contains("round of 32") || r.contains("16th finals") || r.contains("1/16")) return "Seizieme de finale";
        if (r.contains("play-off") || r.contains("playoff")) return "Barrage";
        // Ligue des nations : "League A - 3" = phase de groupes de la ligue A
        if (r.contains("group") || r.matches("^league [a-d] - \\d+$")) return "Phase de groupes";
        if (r.contains("league stage") || r.contains("league phase") || r.contains("phase de ligue")) return "Phase de ligue";
        if (r.contains("regular season") || r.contains("journee")) {
            Matcher m = NUMBER.matcher(r);
            return m.find() ? "Championnat · J" + m.group(1) : "Championnat";
        }
        return round;
    }
}

package ch.scoutlab.analytics;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Rejoue l'evolution du score but par but pour mesurer la CAPACITE A CHANGER LE MATCH :
 * a quel moment un joueur a marque ou fait marquer, et ce que ca a change au resultat.
 */
public final class MomentAnalyzer {

    private MomentAnalyzer() {
    }

    public enum Tag {
        OPENER("Ouvre le score"),
        EQUALIZER("Egalisation"),
        GO_AHEAD("Donne l'avantage"),
        WINNER("But de la victoire"),
        DRAW_SAVER("Arrache le nul"),
        COMEBACK("Remontee"),
        LATE("Dans les 10 dernieres minutes"),
        INSURANCE("Creuse l'ecart");

        private final String label;

        Tag(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** Un but, dans l'ordre chronologique. teamId = equipe qui en beneficie. */
    public record Goal(int minute, Integer extra, long teamId, Long scorerId, Long assistId) {
    }

    /**
     * @param role   "But" ou "Passe decisive"
     * @param points points gagnes grace a cette action (2 = transforme un nul en victoire, 1 = une defaite en nul)
     */
    public record Moment(int minute, Integer extra, String role, int usBefore, int themBefore,
                         int usAfter, int themAfter, List<Tag> tags, int points) {
        public boolean decisive() {
            return tags.contains(Tag.WINNER) || tags.contains(Tag.DRAW_SAVER);
        }
    }

    public static List<Moment> analyse(List<Goal> goals, long teamId, long playerId, int usFinal, int themFinal) {
        List<Moment> moments = new ArrayList<>();
        int us = 0, them = 0;
        boolean wasTrailing = false; // l'equipe a-t-elle ete menee a un moment du match ?
        for (Goal g : goals) {
            boolean ours = g.teamId() == teamId;
            int usBefore = us, themBefore = them;
            if (ours) us++; else them++;
            boolean trailedBefore = wasTrailing;
            if (us < them) wasTrailing = true;
            if (!ours) continue;

            String role = Objects.equals(g.scorerId(), playerId) ? "But"
                    : Objects.equals(g.assistId(), playerId) ? "Passe decisive" : null;
            if (role == null) continue;

            List<Tag> tags = new ArrayList<>();
            int points = 0;
            if (usBefore == 0 && themBefore == 0) tags.add(Tag.OPENER);
            if (usBefore == themBefore - 1) tags.add(Tag.EQUALIZER);
            if (usBefore == themBefore) tags.add(Tag.GO_AHEAD);
            // But qui donne l'avantage DEFINITIF : apres lui, l'adversaire ne rattrape plus
            if (usFinal > themFinal && us == themFinal + 1) {
                tags.add(Tag.WINNER);
                if (usFinal == themFinal + 1) points = 2; // sans ce but : match nul
            }
            // Egalisation qui fixe le score final
            if (usFinal == themFinal && us == usFinal && us == themFinal && tags.contains(Tag.EQUALIZER)) {
                tags.add(Tag.DRAW_SAVER);
                points = 1; // sans ce but : defaite
            }
            // Remontee : l'equipe a ete menee, n'etait pas encore devant, et ne perd pas a la fin
            if (trailedBefore && usBefore <= themBefore && usFinal >= themFinal) tags.add(Tag.COMEBACK);
            if (g.minute() >= 80) tags.add(Tag.LATE);
            if (tags.isEmpty() || (tags.size() == 1 && tags.contains(Tag.LATE))) {
                if (usBefore > themBefore) tags.add(0, Tag.INSURANCE);
            }
            moments.add(new Moment(g.minute(), g.extra(), role, usBefore, themBefore, us, them, tags, points));
        }
        return moments;
    }
}

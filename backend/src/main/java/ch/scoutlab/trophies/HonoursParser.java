package ch.scoutlab.trophies;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Lit la section "Honours" (palmares) d'un article Wikipedia en anglais et la range en
 * trophees de CLUB, de SELECTION et INDIVIDUELS.
 *
 * Format typique :
 * <pre>
 * '''Barcelona'''
 * *[[La Liga]]: [[2022–23 La Liga|2022–23]], 2024–25
 * '''Spain'''
 * *[[UEFA Nations League]]: runner-up: 2024–25
 * '''Individual'''
 * *[[Golden Boy (award)|Golden Boy]]: 2021
 * </pre>
 */
public final class HonoursParser {

    /** Un titre : competition, rang (Vainqueur, Finaliste, 3e place) et saisons. */
    public record Title(String competition, String place, List<String> seasons) {
    }

    public record TrophyGroup(String team, List<Title> titles) {
    }

    public record Honours(List<TrophyGroup> club, List<TrophyGroup> national, List<Title> individual) {
        public boolean isEmpty() {
            return club.isEmpty() && national.isEmpty() && individual.isEmpty();
        }
    }

    /** Pays (en anglais, comme sur Wikipedia) : un groupe "Spain", "Spain U23" ou "Turkey U21" est une selection. */
    private static final Set<String> NATIONS = Set.of("spain", "germany", "france", "england", "portugal", "netherlands",
            "belgium", "italy", "argentina", "brazil", "croatia", "turkey", "turkiye", "morocco", "uruguay", "colombia",
            "united states", "mexico", "japan", "south korea", "korea republic", "switzerland", "denmark", "poland",
            "austria", "norway", "sweden", "serbia", "senegal", "nigeria", "ghana", "ivory coast", "cameroon", "egypt",
            "algeria", "scotland", "wales", "ukraine", "czech republic", "hungary", "ecuador", "canada", "australia",
            "chile", "georgia", "slovenia", "slovakia", "greece", "ireland", "republic of ireland", "northern ireland",
            "paraguay", "peru", "venezuela", "tunisia", "mali", "guinea", "albania", "kosovo", "bosnia and herzegovina",
            "romania", "bulgaria", "iceland", "finland", "russia", "iran", "saudi arabia", "qatar", "jamaica");

    private static final Pattern REF_BLOCK = Pattern.compile("<ref[^>/]*>.*?</ref>", Pattern.DOTALL);
    private static final Pattern REF_SELF = Pattern.compile("<ref[^>]*/>");
    private static final Pattern TEMPLATE = Pattern.compile("\\{\\{[^{}]*\\}\\}");
    private static final Pattern LINK = Pattern.compile("\\[\\[(?:[^|\\]]*\\|)?([^\\]]*)\\]\\]");
    private static final Pattern TAG = Pattern.compile("<[^>]+>");

    private HonoursParser() {
    }

    public static Honours parse(String wikitext) {
        Map<String, List<Title>> club = new LinkedHashMap<>();
        Map<String, List<Title>> national = new LinkedHashMap<>();
        List<Title> individual = new ArrayList<>();
        String group = null;
        String hint = null; // "club" / "international" / "individual" si la page utilise des sous-titres

        for (String raw : wikitext.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("==")) {
                String header = clean(line.replace("=", ""));
                String h = header.toLowerCase(Locale.ROOT);
                if (h.startsWith("honours")) continue;
                if (h.equals("club") || h.equals("international") || h.equals("individual")) {
                    hint = h;
                    group = h.equals("individual") ? "Individual" : null;
                } else {
                    group = header;
                }
                continue;
            }
            if (line.startsWith("'''") || line.startsWith(";")) {
                group = clean(line.replaceFirst("^;", ""));
                continue;
            }
            if (!line.startsWith("*") || group == null && hint == null) continue;

            String text = clean(line.replaceFirst("^\\*+", ""));
            int colon = text.indexOf(':');
            String competition = colon < 0 ? text : text.substring(0, colon).trim();
            String rest = colon < 0 ? "" : text.substring(colon + 1).trim();
            String g = group != null ? group : hint;
            String kind = kindOf(g, hint);
            for (Title t : titles(competition, rest)) {
                switch (kind) {
                    case "individual" -> individual.add(t);
                    case "national" -> national.computeIfAbsent(g, k -> new ArrayList<>()).add(t);
                    default -> club.computeIfAbsent(g, k -> new ArrayList<>()).add(t);
                }
            }
        }
        return new Honours(toGroups(club), toGroups(national), individual);
    }

    /** "2022–23, 2024–25; runner-up: 2023–24" -> un titre "Vainqueur" et un titre "Finaliste". */
    static List<Title> titles(String competition, String rest) {
        List<Title> out = new ArrayList<>();
        if (rest.isEmpty()) {
            out.add(new Title(competition, "Vainqueur", List.of()));
            return out;
        }
        for (String segment : rest.split(";")) {
            String s = segment.trim();
            if (s.isEmpty()) continue;
            String lower = s.toLowerCase(Locale.ROOT);
            String comp = competition.toLowerCase(Locale.ROOT);
            String place = lower.startsWith("runner") || comp.contains("silver") ? "Finaliste"
                    : lower.startsWith("third") || comp.contains("bronze") ? "3e place"
                    : lower.startsWith("fourth") ? "4e place" : "Vainqueur";
            if ((lower.startsWith("runner") || lower.startsWith("third") || lower.startsWith("fourth")) && s.contains(":")) {
                s = s.substring(s.indexOf(':') + 1);
            }
            List<String> seasons = new ArrayList<>();
            // Saisons separees par des virgules, ou juste par un espace ("2024–25 2025–26")
            for (String part : s.split(",|(?<=\\d)\\s+(?=\\d)")) {
                String p = part.trim().replaceAll("[.;]+$", "");
                if (!p.isEmpty()) seasons.add(p);
            }
            out.add(new Title(competition, place, seasons));
        }
        return out;
    }

    private static String kindOf(String group, String hint) {
        String g = group == null ? "" : normalize(group);
        if (g.startsWith("individual")) return "individual";
        if ("international".equals(hint) || isNation(g)) return "national";
        return "club";
    }

    static boolean isNation(String normalizedGroup) {
        if (normalizedGroup.matches(".*\\bu-?\\d{2}\\b.*") || normalizedGroup.contains("olympic")) return true;
        return NATIONS.stream().anyMatch(n -> normalizedGroup.equals(n) || normalizedGroup.startsWith(n + " "));
    }

    /** Retire references, modeles, liens et mise en forme du wikitext. */
    static String clean(String s) {
        String out = REF_BLOCK.matcher(s).replaceAll("");
        out = REF_SELF.matcher(out).replaceAll("");
        String before;
        do {
            before = out;
            out = TEMPLATE.matcher(out).replaceAll("");
        } while (!out.equals(before));
        out = LINK.matcher(out).replaceAll("$1");
        out = TAG.matcher(out).replaceAll("").replace("&nbsp;", " ");
        return out.replace("'''", "").replace("''", "").replaceAll("\\s+", " ").trim().replaceAll("[,]+$", "");
    }

    private static String normalize(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
    }

    private static List<TrophyGroup> toGroups(Map<String, List<Title>> map) {
        return map.entrySet().stream().map(e -> new TrophyGroup(e.getKey(), e.getValue())).toList();
    }
}

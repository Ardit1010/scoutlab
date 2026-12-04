package ch.scoutlab.config;

import ch.scoutlab.analytics.Stage;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Parametres metier de l'application (prefixe "scoutlab" dans application.properties).
 *
 * @param season  force UNE saison (0 = non utilise)
 * @param seasons saisons analysees (vide = les saisons du plan GRATUIT d'API-Football : annee-4 a annee-2)
 */
@ConfigurationProperties(prefix = "scoutlab")
public record ScoutlabProperties(
        int season,
        List<Integer> seasons,
        int bigTeamTopN,
        int percentileMinMinutes,
        int lowSampleMinutes,
        boolean demoData,
        ApiFootball apiFootball,
        PitchApi pitchApi,
        List<String> bigNationalTeams,
        List<Stage> bigStages) {

    /** PitchAPI : gratuit, 15 000 requetes/jour, saison precedente + saison en cours. */
    public record PitchApi(String key, String baseUrl) {
        public boolean hasKey() {
            return key != null && !key.isBlank();
        }
    }

    public ScoutlabProperties {
        pitchApi = pitchApi == null ? new PitchApi("", "https://api.pitchapi.dev") : pitchApi;
        seasons = seasons == null ? List.of() : seasons.stream().sorted().distinct().toList();
        bigNationalTeams = bigNationalTeams == null ? List.of() : List.copyOf(bigNationalTeams);
        bigStages = bigStages == null ? List.of(Stage.QUARTER, Stage.SEMI, Stage.FINAL) : List.copyOf(bigStages);
    }

    public record ApiFootball(String key, String baseUrl, long minIntervalMs, int quotaReserve) {
        public boolean hasKey() {
            return key != null && !key.isBlank();
        }
    }

    /**
     * Saisons analysees, de la plus ancienne a la plus recente. Par defaut : les saisons gratuites
     * d'API-Football (annee-4 a annee-2) + celles de PitchAPI si sa cle est configuree (saison precedente et en cours).
     */
    public List<Integer> seasonList() {
        if (!seasons.isEmpty()) return seasons;
        if (season > 0) return List.of(season);
        List<Integer> list = new java.util.ArrayList<>(freeSeasons(LocalDate.now()));
        if (pitchApi.hasKey()) list.addAll(pitchSeasons(LocalDate.now()));
        return list.stream().sorted().distinct().toList();
    }

    /** Premiere saison servie par PitchAPI (gratuit : saison precedente et saison en cours). */
    public int pitchFirstSeason() {
        return currentSeason(LocalDate.now()) - 1;
    }

    /** Vrai si cette saison doit etre importee depuis PitchAPI plutot qu'API-Football. */
    public boolean usesPitch(int season) {
        return pitchApi.hasKey() && season >= pitchFirstSeason();
    }

    public static List<Integer> pitchSeasons(LocalDate today) {
        int current = currentSeason(today);
        return List.of(current - 1, current);
    }

    /** Saison la plus recente analysee. */
    public int effectiveSeason() {
        List<Integer> list = seasonList();
        return list.get(list.size() - 1);
    }

    /** Plan gratuit API-Football : saisons de l'annee-4 a l'annee-2 (en 2026 : 2022, 2023, 2024). */
    public static List<Integer> freeSeasons(LocalDate today) {
        int y = today.getYear();
        return IntStream.rangeClosed(y - 4, y - 2).boxed().toList();
    }

    /** Saison en cours (une saison commence en juillet : decembre 2026 = saison 2026/2027). */
    public static int currentSeason(LocalDate today) {
        return today.getMonthValue() >= 7 ? today.getYear() : today.getYear() - 1;
    }
}

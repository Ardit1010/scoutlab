package ch.scoutlab.ingest;

import ch.scoutlab.config.ScoutlabProperties;
import ch.scoutlab.domain.League;
import ch.scoutlab.ingest.api.ApiFootballClient;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Verifie la cle API-Football : plan, quota du jour, et surtout si la SAISON EN COURS est accessible
 * (le plan gratuit est limite a certaines saisons). Coute 2 requetes.
 */
@Service
public class ApiStatusService {

    private final ApiFootballClient api;
    private final ScoutlabProperties props;

    public ApiStatusService(ApiFootballClient api, ScoutlabProperties props) {
        this.api = api;
        this.props = props;
    }

    public Map<String, Object> check() {
        Map<String, Object> out = new LinkedHashMap<>();
        int season = props.effectiveSeason();
        out.put("keyConfigured", props.apiFootball().hasKey());
        out.put("season", season);
        if (!props.apiFootball().hasKey()) {
            out.put("message", "Aucune cle : ajoutez APIFOOTBALL_KEY dans backend/secrets.properties puis redemarrez.");
            return out;
        }

        // 1. Compte et plan
        Map<String, Object> status = api.raw(u -> u.path("/status").build());
        Map<String, Object> errors = asMap(status.get("errors"));
        if (!errors.isEmpty()) {
            out.put("ok", false);
            out.put("message", "Cle refusee par API-Football : " + errors.values());
            return out;
        }
        Map<String, Object> response = asMap(status.get("response"));
        Map<String, Object> subscription = asMap(response.get("subscription"));
        Map<String, Object> requests = asMap(response.get("requests"));
        out.put("plan", subscription.get("plan"));
        out.put("active", subscription.get("active"));
        out.put("requestsToday", requests.get("current"));
        out.put("limitDay", requests.get("limit_day"));

        // 2. La saison en cours est-elle accessible avec ce plan ?
        Map<String, Object> probe = api.raw(u -> u.path("/players").queryParam("league", League.LA_LIGA)
                .queryParam("season", season).queryParam("page", 1).build());
        Map<String, Object> probeErrors = asMap(probe.get("errors"));
        boolean accessible = probeErrors.isEmpty();
        out.put("seasonAccessible", accessible);
        out.put("ok", accessible);
        out.put("message", accessible
                ? "Tout est pret : la saison " + season + "/" + (season + 1) + " est accessible."
                : "Votre plan ne donne pas acces a la saison " + season + "/" + (season + 1) + " : "
                  + probeErrors.values() + ". Indiquez les saisons autorisees dans secrets.properties"
                  + " (ex. scoutlab.seasons=2022,2023,2024).");
        out.put("seasons", props.seasonList());
        out.put("remainingToday", api.remainingToday());
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object o) {
        if (o instanceof Map<?, ?> m) return (Map<String, Object>) m;
        if (o instanceof Collection<?>) return Map.of(); // l'API renvoie [] quand il n'y a rien
        return Map.of();
    }
}

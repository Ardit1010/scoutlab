package ch.scoutlab.ingest.pitch;

import ch.scoutlab.config.ScoutlabProperties;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Client PitchAPI (https://pitchapi.dev). Les reponses sont lues comme des Map JSON : {"data": ...}.
 * Plan gratuit : 15 000 requetes/jour, 600/minute.
 */
@Component
public class PitchApiClient {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {};
    private static final long MIN_INTERVAL_MS = 120; // 600 requetes/minute maximum

    public static class PitchApiException extends RuntimeException {
        public PitchApiException(String message) {
            super(message);
        }
    }

    private final ScoutlabProperties.PitchApi config;
    private final RestClient http;
    private long lastCallAt = 0;
    private int requestsMade = 0;

    public PitchApiClient(ScoutlabProperties props) {
        this.config = props.pitchApi();
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(60));
        this.http = RestClient.builder().baseUrl(config.baseUrl()).requestFactory(factory)
                .defaultHeader("X-API-KEY", config.key() == null ? "" : config.key())
                .build();
    }

    /** Matchs d'une competition pour une saison ("2025/2026" ou "2026"). */
    public List<Map<String, Object>> leagueMatches(String leagueId, String season) {
        Object data = get("/v1/leagues/{id}/matches?season={s}&status=played", leagueId, season);
        return Json.list(data instanceof Map<?, ?> m ? m.get("matches") : data);
    }

    public Map<String, Object> match(String matchId) {
        return Json.map(get("/v1/matches/{id}", matchId));
    }

    public List<Map<String, Object>> matchPlayers(String matchId) {
        return Json.list(get("/v1/matches/{id}/players", matchId));
    }

    public List<Map<String, Object>> matchEvents(String matchId) {
        return Json.list(Json.map(get("/v1/matches/{id}/events", matchId)).get("events"));
    }

    public Map<String, Object> lineups(String matchId) {
        return Json.map(get("/v1/matches/{id}/lineups", matchId));
    }

    public int requestsMade() {
        return requestsMade;
    }

    private synchronized Object get(String uri, Object... vars) {
        if (!config.hasKey()) throw new PitchApiException("Aucune cle PitchAPI : ajoutez PITCHAPI_KEY dans secrets.properties.");
        long wait = lastCallAt + MIN_INTERVAL_MS - System.currentTimeMillis();
        if (wait > 0) {
            try {
                Thread.sleep(wait);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new PitchApiException("Import interrompu");
            }
        }
        lastCallAt = System.currentTimeMillis();
        requestsMade++;
        try {
            Map<String, Object> body = http.get().uri(uri, vars).retrieve().body(MAP);
            return body == null ? null : body.get("data");
        } catch (HttpClientErrorException e) {
            // 404 = donnees absentes pour ce match (ex. pas de stats joueurs) : on continue sans
            if (e.getStatusCode().value() == 404) return null;
            throw new PitchApiException("PitchAPI " + e.getStatusCode().value() + " : " + e.getResponseBodyAsString());
        }
    }
}

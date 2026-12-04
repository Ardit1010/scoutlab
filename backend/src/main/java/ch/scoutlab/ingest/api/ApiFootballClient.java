package ch.scoutlab.ingest.api;

import ch.scoutlab.config.ScoutlabProperties;
import ch.scoutlab.ingest.api.ApiFootballModels.ApiResponse;
import ch.scoutlab.ingest.api.ApiFootballModels.FixtureEntry;
import ch.scoutlab.ingest.api.ApiFootballModels.FixtureTeamPlayers;
import ch.scoutlab.ingest.api.ApiFootballModels.PlayerEntry;
import ch.scoutlab.ingest.api.ApiFootballModels.StandingsEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;

import java.net.URI;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Client HTTP pour API-Football v3.
 * Respecte la limite de debit du plan gratuit et s'arrete avant d'epuiser le quota journalier.
 */
@Component
public class ApiFootballClient {

    private static final Logger log = LoggerFactory.getLogger(ApiFootballClient.class);

    private final ScoutlabProperties.ApiFootball config;
    private final RestClient http;
    private long lastCallAt = 0;
    private Integer remainingToday;
    private int requestsMade = 0;

    public ApiFootballClient(ScoutlabProperties props) {
        this.config = props.apiFootball();
        // Delais maximum : un appel bloque ne doit jamais figer l'import
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(java.time.Duration.ofSeconds(10));
        factory.setReadTimeout(java.time.Duration.ofSeconds(60));
        this.http = RestClient.builder().baseUrl(config.baseUrl()).requestFactory(factory)
                .defaultHeader("x-apisports-key", config.key() == null ? "" : config.key())
                .build();
    }

    public List<StandingsEntry> standings(long leagueId, int season) {
        return call(u -> u.path("/standings").queryParam("league", leagueId).queryParam("season", season).build(),
                new ParameterizedTypeReference<ApiResponse<StandingsEntry>>() {}).response();
    }

    public ApiResponse<PlayerEntry> players(Map<String, Object> params) {
        return call(u -> {
            u.path("/players");
            params.forEach(u::queryParam);
            return u.build();
        }, new ParameterizedTypeReference<>() {});
    }

    public List<FixtureEntry> fixturesOfTeam(long teamId, int season) {
        return call(u -> u.path("/fixtures").queryParam("team", teamId).queryParam("season", season).build(),
                new ParameterizedTypeReference<ApiResponse<FixtureEntry>>() {}).response();
    }

    public List<FixtureTeamPlayers> playersOfFixture(long fixtureId) {
        return call(u -> u.path("/fixtures/players").queryParam("fixture", fixtureId).build(),
                new ParameterizedTypeReference<ApiResponse<FixtureTeamPlayers>>() {}).response();
    }

    /** Requete brute renvoyant le JSON sous forme de Map (pour /status et /leagues). */
    public Map<String, Object> raw(Function<UriBuilder, URI> uri) {
        if (!config.hasKey()) {
            throw new ApiFootballException("Aucune cle API : ajoutez APIFOOTBALL_KEY dans backend/secrets.properties.");
        }
        throttle();
        ResponseEntity<Map<String, Object>> res = http.get().uri(uri).retrieve()
                .toEntity(new ParameterizedTypeReference<>() {});
        requestsMade++;
        String remaining = res.getHeaders().getFirst("x-ratelimit-requests-remaining");
        if (remaining != null) remainingToday = Integer.parseInt(remaining.trim());
        return res.getBody() == null ? Map.of() : res.getBody();
    }

    public List<ApiFootballModels.EventEntry> eventsOfFixture(long fixtureId) {
        return call(u -> u.path("/fixtures/events").queryParam("fixture", fixtureId).build(),
                new ParameterizedTypeReference<ApiResponse<ApiFootballModels.EventEntry>>() {}).response();
    }

    public List<ApiFootballModels.TrophyEntry> trophiesOfPlayer(long playerId) {
        return call(u -> u.path("/trophies").queryParam("player", playerId).build(),
                new ParameterizedTypeReference<ApiResponse<ApiFootballModels.TrophyEntry>>() {}).response();
    }

    public Integer remainingToday() {
        return remainingToday;
    }

    public int requestsMade() {
        return requestsMade;
    }

    private <T> ApiResponse<T> call(Function<UriBuilder, URI> uri, ParameterizedTypeReference<ApiResponse<T>> type) {
        if (!config.hasKey()) {
            throw new ApiFootballException("Aucune cle API : definissez la variable d'environnement APIFOOTBALL_KEY.");
        }
        if (remainingToday != null && remainingToday <= config.quotaReserve()) {
            throw new QuotaExhaustedException(remainingToday);
        }
        throttle();
        ResponseEntity<ApiResponse<T>> res = http.get().uri(uri).retrieve().toEntity(type);
        requestsMade++;
        String remaining = res.getHeaders().getFirst("x-ratelimit-requests-remaining");
        if (remaining != null) {
            remainingToday = Integer.parseInt(remaining.trim());
        }
        ApiResponse<T> body = res.getBody();
        if (body == null) throw new ApiFootballException("Reponse vide d'API-Football");
        if (hasErrors(body.errors())) throw new ApiFootballException("API-Football : " + body.errors());
        log.debug("API-Football OK, quota restant aujourd'hui : {}", remainingToday);
        return body.response() == null ? new ApiResponse<>(body.errors(), 0, body.paging(), List.of()) : body;
    }

    /** "errors" vaut [] quand tout va bien, ou un objet {"cle": "message"} en cas de probleme. */
    private static boolean hasErrors(Object errors) {
        if (errors instanceof Collection<?> c) return !c.isEmpty();
        if (errors instanceof Map<?, ?> m) return !m.isEmpty();
        return false;
    }

    private void throttle() {
        long wait = lastCallAt + config.minIntervalMs() - System.currentTimeMillis();
        if (wait > 0) {
            try {
                Thread.sleep(wait);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ApiFootballException("Import interrompu");
            }
        }
        lastCallAt = System.currentTimeMillis();
    }

    public static class ApiFootballException extends RuntimeException {
        public ApiFootballException(String message) {
            super(message);
        }
    }

    public static class QuotaExhaustedException extends ApiFootballException {
        public QuotaExhaustedException(int remaining) {
            super("Quota journalier presque epuise (" + remaining + " requetes restantes). Relancez demain : "
                    + "les matchs deja importes ne seront pas redemandes.");
        }
    }
}

package ch.scoutlab.ingest;

import ch.scoutlab.comparison.dto.Dtos.PlayerDto;
import ch.scoutlab.config.ScoutlabProperties;
import ch.scoutlab.domain.League;
import ch.scoutlab.ingest.ImportService.ImportReport;
import ch.scoutlab.ingest.api.ApiFootballClient.ApiFootballException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Endpoints d'administration pour alimenter la base.
 * A proteger par authentification avant toute mise en ligne (prevu avec l'espace Scouting).
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final ImportService importer;
    private final DatasetService dataset;
    private final DemoDataSeeder demo;
    private final ScoutlabProperties props;
    private final ApiStatusService apiStatus;
    private final ch.scoutlab.ingest.pitch.PitchImportService pitch;

    public AdminController(ImportService importer, DatasetService dataset, DemoDataSeeder demo,
                           ScoutlabProperties props, ApiStatusService apiStatus,
                           ch.scoutlab.ingest.pitch.PitchImportService pitch) {
        this.pitch = pitch;
        this.importer = importer;
        this.dataset = dataset;
        this.demo = demo;
        this.props = props;
        this.apiStatus = apiStatus;
    }

    /** Teste la cle : plan, quota, acces a la saison en cours (2 requetes). */
    @PostMapping("/api-status")
    public Map<String, Object> apiStatus() {
        return apiStatus.check();
    }

    /** Sans saison : toutes les saisons configurees (5 requetes par saison). */
    @PostMapping("/import/standings")
    public ImportReport standings(@RequestParam(required = false) Integer season) {
        return season == null ? importer.importStandingsAllSeasons() : importer.importStandings(season);
    }

    @PostMapping("/import/player-search")
    public List<PlayerDto> searchPlayer(@RequestParam String name,
                                        @RequestParam(defaultValue = "" + League.LA_LIGA) long league,
                                        @RequestParam(required = false) Integer season) {
        return importer.searchPlayer(name, league, seasonOr(season));
    }

    /** Sans saison : toutes les saisons configurees (club + selection, s'arrete au quota). */
    @PostMapping("/import/players/{playerId}/matches")
    public ImportReport playerMatches(@PathVariable long playerId, @RequestParam(required = false) Integer season) {
        return season == null ? importer.importPlayerMatchesAllSeasons(playerId)
                : importer.importPlayerMatches(playerId, season);
    }

    @PostMapping("/import/leagues/{leagueId}/players")
    public ImportReport leaguePlayers(@PathVariable long leagueId,
                                      @RequestParam(required = false) Integer season,
                                      @RequestParam(defaultValue = "3") int maxPages) {
        return importer.importLeaguePlayers(leagueId, seasonOr(season), maxPages);
    }

    @PostMapping("/demo")
    public Map<String, String> reloadDemo() {
        dataset.resetAll();
        demo.seed();
        return Map.of("dataset", dataset.current());
    }

    public record TeamChoice(Long id, String name, String logo, int rank, boolean followed) {
    }

    /** Equipes d'un championnat (classement le plus recent), pour choisir quelle equipe importer. */
    @org.springframework.web.bind.annotation.GetMapping("/teams")
    public List<TeamChoice> teams(@RequestParam long league) {
        return pitch.teamsOf(league).stream()
                .map(s -> new TeamChoice(s.getTeam().getId(), s.getTeam().getName(), s.getTeam().getLogo(), s.getRank(),
                        s.getTeam().isFollowed()))
                .toList();
    }

    /** Importe tous les matchs (et donc tous les joueurs) d'une equipe sur les saisons recentes, via PitchAPI. */
    @PostMapping("/import/teams/{teamId}")
    public ImportReport importTeam(@PathVariable long teamId) {
        return importer.importTeamAllSeasons(teamId);
    }

    /** Corrige le tour des matchs de Coupe d'Europe importes depuis PitchAPI. */
    @PostMapping("/pitch/fix-rounds")
    public Map<String, Object> fixRounds() {
        return Map.of("fixed", pitch.fixCupRounds());
    }

    /** Supprime les matchs PitchAPI (a reimporter ensuite) sans toucher aux donnees API-Football. */
    @PostMapping("/pitch/purge")
    public Map<String, Object> purgePitch() {
        return Map.of("fixturesDeleted", pitch.purgeImportedMatches());
    }

    @PostMapping("/reset")
    public Map<String, String> reset() {
        dataset.resetAll();
        return Map.of("dataset", dataset.current());
    }

    @ExceptionHandler(ch.scoutlab.ingest.pitch.PitchApiClient.PitchApiException.class)
    public ResponseEntity<Map<String, String>> pitchError(RuntimeException e) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", e.getMessage()));
    }

    @ExceptionHandler(ApiFootballException.class)
    public ResponseEntity<Map<String, String>> apiError(ApiFootballException e) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", e.getMessage()));
    }

    private int seasonOr(Integer season) {
        return season != null ? season : props.effectiveSeason();
    }
}

package ch.scoutlab.ingest;

import ch.scoutlab.comparison.dto.Dtos.PlayerDto;
import ch.scoutlab.domain.Fixture;
import ch.scoutlab.domain.League;
import ch.scoutlab.domain.Player;
import ch.scoutlab.domain.PlayerMatchStat;
import ch.scoutlab.domain.PlayerSeasonStat;
import ch.scoutlab.domain.Position;
import ch.scoutlab.domain.Standing;
import ch.scoutlab.domain.StatBlock;
import ch.scoutlab.domain.Team;
import ch.scoutlab.ingest.api.ApiFootballClient;
import ch.scoutlab.ingest.api.ApiFootballClient.QuotaExhaustedException;
import ch.scoutlab.ingest.api.ApiFootballModels.ApiResponse;
import ch.scoutlab.ingest.api.ApiFootballModels.FixtureEntry;
import ch.scoutlab.ingest.api.ApiFootballModels.FixtureTeamPlayers;
import ch.scoutlab.ingest.api.ApiFootballModels.LeagueRef;
import ch.scoutlab.ingest.api.ApiFootballModels.PlayerEntry;
import ch.scoutlab.ingest.api.ApiFootballModels.StandingRow;
import ch.scoutlab.ingest.api.ApiFootballModels.StandingsEntry;
import ch.scoutlab.ingest.api.ApiFootballModels.StatEntry;
import ch.scoutlab.ingest.api.ApiFootballModels.TeamRef;
import ch.scoutlab.config.ScoutlabProperties;
import ch.scoutlab.ingest.pitch.PitchImportService;
import java.util.LinkedHashSet;
import java.util.Set;
import ch.scoutlab.domain.MatchEvent;
import ch.scoutlab.domain.TeamMatchStat;
import ch.scoutlab.ingest.api.ApiFootballModels;
import ch.scoutlab.repository.MatchEventRepository;
import ch.scoutlab.repository.TeamMatchStatRepository;
import ch.scoutlab.repository.FixtureRepository;
import ch.scoutlab.repository.LeagueRepository;
import ch.scoutlab.repository.PlayerMatchStatRepository;
import ch.scoutlab.repository.PlayerRepository;
import ch.scoutlab.repository.PlayerSeasonStatRepository;
import ch.scoutlab.repository.StandingRepository;
import ch.scoutlab.repository.TeamRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * ETL : extrait les donnees d'API-Football, les transforme et les charge dans la base.
 * Chaque match est enregistre dans sa propre transaction : si le quota est atteint,
 * ce qui est deja importe reste en base et la prochaine execution reprend la ou elle s'est arretee.
 */
@Service
public class ImportService {

    private static final Logger log = LoggerFactory.getLogger(ImportService.class);
    private static final Set<String> FINISHED = Set.of("FT", "AET", "PEN");
    private static final List<Long> BIG5 = List.of(League.LA_LIGA, League.PREMIER_LEAGUE, League.SERIE_A,
            League.BUNDESLIGA, League.LIGUE_1);

    public record ImportReport(String message, int requestsUsed, Integer quotaRemaining, int imported, int pending) {
    }

    private final ApiFootballClient api;
    private final DatasetService dataset;
    private final TransactionTemplate tx;
    private final LeagueRepository leagues;
    private final TeamRepository teams;
    private final StandingRepository standings;
    private final PlayerRepository players;
    private final FixtureRepository fixtures;
    private final PlayerMatchStatRepository matchStats;
    private final PlayerSeasonStatRepository seasonStats;
    private final TeamMatchStatRepository teamMatchStats;
    private final MatchEventRepository matchEvents;
    private final ScoutlabProperties props;
    private final PitchImportService pitch;

    public ImportService(ApiFootballClient api, DatasetService dataset, TransactionTemplate tx,
                         LeagueRepository leagues, TeamRepository teams, StandingRepository standings,
                         PlayerRepository players, FixtureRepository fixtures,
                         PlayerMatchStatRepository matchStats, PlayerSeasonStatRepository seasonStats,
                         TeamMatchStatRepository teamMatchStats, MatchEventRepository matchEvents,
                         ScoutlabProperties props, PitchImportService pitch) {
        this.props = props;
        this.pitch = pitch;
        this.teamMatchStats = teamMatchStats;
        this.matchEvents = matchEvents;
        this.api = api;
        this.dataset = dataset;
        this.tx = tx;
        this.leagues = leagues;
        this.teams = teams;
        this.standings = standings;
        this.players = players;
        this.fixtures = fixtures;
        this.matchStats = matchStats;
        this.seasonStats = seasonStats;
    }

    // ------------------------------------------------------------------ Classements (5 requetes)

    public ImportReport importStandings(int season) {
        if (props.usesPitch(season)) return pitch.importStandings(season); // saisons recentes : PitchAPI
        dataset.switchToRealData();
        int before = api.requestsMade();
        int count = 0;
        for (Long leagueId : BIG5) {
            for (StandingsEntry entry : api.standings(leagueId, season)) {
                List<StandingRow> rows = entry.league().standings().isEmpty() ? List.of() : entry.league().standings().get(0);
                count += tx.execute(st -> saveStandings(leagueId, season, rows));
            }
        }
        return report(count + " equipes classees importees (top 5 championnats).", before, count, 0);
    }

    private int saveStandings(Long leagueId, int season, List<StandingRow> rows) {
        League league = leagues.getReferenceById(leagueId);
        for (StandingRow row : rows) {
            Team team = upsertTeam(row.team());
            team.setDomesticLeague(league);
            Standing s = standings.findByLeagueIdAndSeasonAndTeamId(leagueId, season, team.getId())
                    .orElseGet(() -> new Standing(league, season, team, row.rank()));
            s.setRank(row.rank());
            standings.save(s);
        }
        return rows.size();
    }

    // ------------------------------------------------------------------ Recherche d'un joueur (1 requete)

    public List<PlayerDto> searchPlayer(String name, long leagueId, int season) {
        dataset.switchToRealData();
        ApiResponse<PlayerEntry> res = api.players(Map.of("search", name, "league", leagueId, "season", season));
        return tx.execute(st -> res.response().stream()
                .map(e -> {
                    Player p = savePlayerWithSeasonStats(e, leagueId, season);
                    p.setFollowed(true); // un joueur recherche est suivi et mis a jour chaque nuit
                    return PlayerDto.from(p);
                })
                .toList());
    }

    // ------------------------------------------------------------------ Mise a jour des joueurs suivis

    /**
     * Complete les donnees petit a petit (appele chaque nuit par {@link NightlyUpdateJob}) :
     * classements manquants puis matchs des joueurs suivis, saison par saison.
     */
    public List<ImportReport> updateFollowedPlayers() {
        List<ImportReport> reports = new ArrayList<>();
        reports.add(importStandingsAllSeasons());
        List<Long> ids = tx.execute(st -> players.findByFollowedTrue().stream().map(Player::getId).toList());
        for (Long id : ids) {
            ImportReport r = importPlayerMatchesAllSeasons(id);
            reports.add(r);
            if (r.pending() > 0) break; // quota atteint : on reprendra la nuit suivante
        }
        // Equipes importees en entier : nouveaux matchs des saisons recentes (PitchAPI)
        for (Long teamId : pitch.followedTeams()) {
            reports.add(importTeamAllSeasons(teamId));
        }
        return reports;
    }

    /** Tous les matchs d'une equipe sur les saisons servies par PitchAPI (saison precedente + en cours). */
    public ImportReport importTeamAllSeasons(long teamId) {
        List<String> messages = new ArrayList<>();
        int imported = 0, pending = 0, requests = 0;
        for (int season : props.seasonList()) {
            if (!props.usesPitch(season)) continue;
            ImportReport r = pitch.importTeamSeason(teamId, season);
            messages.add(r.message());
            imported += r.imported();
            pending += r.pending();
            requests += r.requestsUsed();
        }
        if (messages.isEmpty()) messages.add("Aucune saison PitchAPI configuree (cle PITCHAPI_KEY absente ?).");
        return new ImportReport(String.join(" | ", messages), requests, null, imported, pending);
    }

    // ------------------------------------------------------------------ Tous les joueurs d'un championnat (1 requete / page)

    /** Population de reference pour les percentiles (~20 joueurs par page). */
    public ImportReport importLeaguePlayers(long leagueId, int season, int maxPages) {
        dataset.switchToRealData();
        int before = api.requestsMade();
        int page = 1, total = 1, saved = 0;
        try {
            while (page <= total && page <= maxPages) {
                final int p = page;
                ApiResponse<PlayerEntry> res = api.players(Map.of("league", leagueId, "season", season, "page", p));
                total = res.paging() == null || res.paging().total() == null ? 1 : res.paging().total();
                saved += tx.execute(st -> {
                    res.response().forEach(e -> savePlayerWithSeasonStats(e, leagueId, season));
                    return res.response().size();
                });
                page++;
            }
        } catch (QuotaExhaustedException e) {
            return report(e.getMessage() + " (page " + page + "/" + total + ")", before, saved, total - page + 1);
        }
        return report(saved + " joueurs importes (" + (page - 1) + "/" + total + " pages).", before, saved,
                Math.max(0, total - page + 1));
    }

    private Player savePlayerWithSeasonStats(PlayerEntry e, long mainLeagueId, int season) {
        Player player = players.findById(e.player().id()).orElseGet(() -> new Player(e.player().id(), e.player().name()));
        player.setName(e.player().name());
        player.setFullName(join(e.player().firstname(), e.player().lastname()));
        player.setNationality(e.player().nationality());
        player.setPhoto(e.player().photo());
        if (e.player().birth() != null && e.player().birth().date() != null) {
            player.setBirthDate(LocalDate.parse(e.player().birth().date()));
        }

        List<StatEntry> stats = e.statistics() == null ? List.of() : e.statistics();
        // Equipe principale : celle ou il a le plus joue dans le championnat demande
        stats.stream()
                .filter(s -> s.league() != null && s.league().id() == mainLeagueId)
                .max(Comparator.comparingInt(s -> nz(s.games().minutes())))
                .ifPresent(s -> {
                    Team team = upsertTeam(s.team());
                    leagues.findById(mainLeagueId).filter(League::isBig5).ifPresent(team::setDomesticLeague);
                    player.setTeam(team);
                    if (s.games() != null && Position.fromApi(s.games().position()) != null) {
                        player.setPosition(Position.fromApi(s.games().position()));
                    }
                });
        // Selection nationale : l'equipe qui porte le nom de sa nationalite (ex. "Spain")
        stats.stream()
                .filter(s -> s.team() != null && s.team().name() != null && e.player().nationality() != null)
                .filter(s -> s.team().name().equalsIgnoreCase(e.player().nationality()))
                .findFirst()
                .ifPresent(s -> player.setNationalTeam(upsertTeam(s.team())));

        // save() renvoie l'instance geree par JPA (l'id est fixe a la main, donc c'est un merge)
        Player managed = players.save(player);
        saveSeasonStats(managed, stats, season);
        return managed;
    }

    /** Totaux de saison par competition (uniquement les championnats connus en base). */
    private void saveSeasonStats(Player managed, List<StatEntry> statsOrNull, int season) {
        List<StatEntry> stats = statsOrNull == null ? List.of() : statsOrNull;
        for (StatEntry s : stats) {
            if (s.league() == null || s.team() == null || !leagues.existsById(s.league().id())) continue;
            League league = leagues.getReferenceById(s.league().id());
            Team team = upsertTeam(s.team());
            Position pos = s.games() == null ? managed.getPosition() : Position.fromApi(s.games().position());
            StatBlock block = toBlock(s);
            Double rating = s.games() == null ? null : parseDouble(s.games().rating());
            Integer accuracy = s.passes() == null ? null : parsePercent(s.passes().accuracy());
            int apps = s.games() == null ? 0 : nz(s.games().appearences());
            seasonStats.findByPlayerIdAndLeagueIdAndSeasonAndTeamId(managed.getId(), league.getId(), season, team.getId())
                    .ifPresentOrElse(
                            existing -> existing.update(pos, apps, rating, accuracy, block),
                            () -> seasonStats.save(new PlayerSeasonStat(managed, league, team, season, pos, apps,
                                    rating, accuracy, block)));
        }
    }

    // ------------------------------------------------------------------ Matchs d'un joueur (1 + 1 requete par match)

    /**
     * Importe tous les matchs termines du joueur : avec son club ET avec sa selection nationale.
     * Chaque requete /fixtures/players enregistre les stats de TOUS les joueurs du match :
     * les matchs ne sont jamais redemandes.
     */
    public ImportReport importPlayerMatches(long playerId, int season) {
        if (props.usesPitch(season)) return pitch.importPlayerSeason(playerId, season); // saisons recentes : PitchAPI
        dataset.switchToRealData();
        int before = api.requestsMade();
        String label = season + "/" + (season + 1);

        List<FixtureEntry> finished = new ArrayList<>();
        try {
            // 1. Equipes du joueur CETTE saison : club(s) et selection (1 requete)
            ApiResponse<PlayerEntry> res = api.players(Map.of("id", playerId, "season", season));
            if (res.response().isEmpty()) {
                return report("Saison " + label + " : aucune donnee pour ce joueur.", before, 0, 0);
            }
            PlayerEntry entry = res.response().get(0);
            Set<Long> teamIds = new LinkedHashSet<>();
            for (StatEntry s : entry.statistics() == null ? List.<StatEntry>of() : entry.statistics()) {
                if (s.team() != null && s.games() != null && nz(s.games().minutes()) > 0) teamIds.add(s.team().id());
            }
            tx.executeWithoutResult(st -> saveSeasonOfPlayer(entry, season));

            // 2. Matchs termines de chacune de ces equipes (1 requete par equipe)
            for (Long teamId : teamIds) {
                api.fixturesOfTeam(teamId, season).stream()
                        .filter(f -> f.fixture().status() != null && FINISHED.contains(f.fixture().status().code()))
                        .filter(f -> !isFriendly(f.league() == null ? null : f.league().name()))
                        .filter(f -> !matchStats.existsByFixtureId(f.fixture().id()))
                        .filter(f -> finished.stream().noneMatch(x -> x.fixture().id().equals(f.fixture().id())))
                        .forEach(finished::add);
            }
        } catch (QuotaExhaustedException e) {
            return report(e.getMessage(), before, 0, 1);
        }

        int done = 0;
        try {
            for (FixtureEntry f : finished) {
                List<FixtureTeamPlayers> lineups = api.playersOfFixture(f.fixture().id());
                tx.executeWithoutResult(st -> saveFixture(f, lineups, season));
                // Minute des buts : seulement si le joueur a marque ou fait marquer (economise le quota gratuit)
                if (involvedInGoal(lineups, playerId)) {
                    var events = api.eventsOfFixture(f.fixture().id());
                    tx.executeWithoutResult(st -> saveGoalEvents(f, events));
                }
                done++;
                log.info("Match {} importe ({}/{})", f.fixture().id(), done, finished.size());
            }
        } catch (QuotaExhaustedException e) {
            return report("Saison " + label + " : " + e.getMessage(), before, done, finished.size() - done);
        }
        return report("Saison " + label + " : " + done + " nouveaux matchs importes.", before, done, 0);
    }

    /** Importe les matchs du joueur sur toutes les saisons configurees (s'arrete si le quota est atteint). */
    public ImportReport importPlayerMatchesAllSeasons(long playerId) {
        int before = api.requestsMade();
        List<String> messages = new ArrayList<>();
        int imported = 0, pending = 0;
        for (int season : props.seasonList()) {
            ImportReport r = importPlayerMatches(playerId, season);
            messages.add(r.message());
            imported += r.imported();
            pending += r.pending();
            if (r.pending() > 0) break;
        }
        return report(String.join(" | ", messages), before, imported, pending);
    }

    /** Classements de toutes les saisons configurees (5 requetes par saison, deja importees = ignorees). */
    public ImportReport importStandingsAllSeasons() {
        dataset.switchToRealData(); // sinon les classements de la DEMO comptent comme "deja importes"
        int before = api.requestsMade();
        List<String> messages = new ArrayList<>();
        int imported = 0;
        for (int season : props.seasonList()) {
            // Saisons terminees : une fois suffit. Saisons PitchAPI (dont l'actuelle) : toujours recalculees.
            if (standings.existsBySeason(season) && !props.usesPitch(season)) continue;
            try {
                ImportReport r = importStandings(season);
                messages.add(season + "/" + (season + 1) + " : " + r.imported() + " equipes");
                imported += r.imported();
            } catch (QuotaExhaustedException e) {
                messages.add(e.getMessage());
                break;
            }
        }
        if (messages.isEmpty()) messages.add("Classements deja importes pour toutes les saisons.");
        return report(String.join(" | ", messages), before, imported, 0);
    }

    /**
     * Enregistre les stats de saison d'un joueur sans changer son club ACTUEL
     * (en 2022/23, Guler jouait a Fenerbahce : on ne veut pas l'y renvoyer).
     */
    private void saveSeasonOfPlayer(PlayerEntry e, int season) {
        Player player = players.findById(e.player().id()).orElse(null);
        if (player == null) {
            savePlayerWithSeasonStats(e, League.LA_LIGA, season);
            return;
        }
        if (player.getNationalTeam() == null && e.player().nationality() != null && e.statistics() != null) {
            e.statistics().stream()
                    .filter(s -> s.team() != null && e.player().nationality().equalsIgnoreCase(s.team().name()))
                    .findFirst()
                    .ifPresent(s -> player.setNationalTeam(upsertTeam(s.team())));
        }
        saveSeasonStats(player, e.statistics(), season);
    }

    private void saveFixture(FixtureEntry f, List<FixtureTeamPlayers> lineups, int season) {
        League competition = upsertLeague(f.league());
        Team home = upsertTeam(f.teams().home());
        Team away = upsertTeam(f.teams().away());
        Fixture fixture = fixtures.findById(f.fixture().id()).orElseGet(() -> fixtures.save(new Fixture(
                f.fixture().id(), parseInstant(f.fixture().date()), season, f.league().round(), competition,
                home, away, f.goals() == null ? null : f.goals().home(), f.goals() == null ? null : f.goals().away())));

        for (FixtureTeamPlayers side : lineups) {
            Team team = upsertTeam(side.team());
            int teamPasses = 0, teamKeyPasses = 0, teamShots = 0;
            for (PlayerEntry pe : side.players()) {
                if (pe.statistics() == null || pe.statistics().isEmpty()) continue;
                StatEntry s = pe.statistics().get(0);
                if (s.games() == null || nz(s.games().minutes()) == 0) continue;
                if (s.passes() != null) {
                    teamPasses += nz(s.passes().total());
                    teamKeyPasses += nz(s.passes().key());
                }
                if (s.shots() != null) teamShots += nz(s.shots().total());
                Player player = players.findById(pe.player().id()).orElseGet(() -> {
                    Player p = new Player(pe.player().id(), pe.player().name());
                    p.setPhoto(pe.player().photo());
                    p.setTeam(team);
                    p.setPosition(Position.fromApi(s.games().position()));
                    return players.save(p);
                });
                matchStats.save(new PlayerMatchStat(player, fixture, team, Position.fromApi(s.games().position()),
                        parseDouble(s.games().rating()),
                        s.passes() == null ? null : parsePercent(s.passes().accuracy()), toBlock(s)));
            }
            // Totaux de l'equipe = somme de ses joueurs (sert a mesurer l'influence)
            if (!teamMatchStats.existsByFixtureIdAndTeamId(fixture.getId(), team.getId())) {
                teamMatchStats.save(new TeamMatchStat(fixture, team, teamPasses, teamKeyPasses, teamShots));
            }
        }
    }

    /** Les matchs amicaux ne comptent pas : ils faussent la comparaison. */
    public static boolean isFriendly(String competition) {
        return competition != null && competition.toLowerCase(java.util.Locale.ROOT).contains("friendl");
    }

    private static boolean involvedInGoal(List<FixtureTeamPlayers> lineups, long playerId) {
        return lineups.stream().flatMap(side -> side.players().stream())
                .filter(pe -> pe.player() != null && pe.player().id() == playerId)
                .flatMap(pe -> pe.statistics() == null ? java.util.stream.Stream.empty() : pe.statistics().stream())
                .anyMatch(s -> s.goals() != null && nz(s.goals().total()) + nz(s.goals().assists()) > 0);
    }

    /**
     * Enregistre les buts avec leur minute. Pour un but contre son camp, l'API peut indiquer l'equipe du
     * fautif ou celle qui en profite : on garde l'interpretation qui redonne le score final du match.
     */
    private void saveGoalEvents(FixtureEntry f, List<ApiFootballModels.EventEntry> events) {
        if (matchEvents.existsByFixtureId(f.fixture().id())) return;
        Fixture fixture = fixtures.getReferenceById(f.fixture().id());
        long home = f.teams().home().id(), away = f.teams().away().id();
        List<ApiFootballModels.EventEntry> goals = events.stream()
                .filter(e -> "Goal".equalsIgnoreCase(e.type()) && e.detail() != null
                        && !e.detail().toLowerCase().contains("missed") && e.team() != null && e.time() != null)
                .toList();

        boolean ownGoalTeamIsBeneficiary = scoreMatches(goals, home, true, f) || !scoreMatches(goals, home, false, f);
        for (var e : goals) {
            boolean own = e.detail().toLowerCase().contains("own");
            long teamId = e.team().id();
            if (own && !ownGoalTeamIsBeneficiary) teamId = teamId == home ? away : home;
            MatchEvent.Kind kind = own ? MatchEvent.Kind.OWN_GOAL
                    : e.detail().toLowerCase().contains("penalty") ? MatchEvent.Kind.PENALTY_GOAL : MatchEvent.Kind.GOAL;
            matchEvents.save(new MatchEvent(fixture, teamId, nz(e.time().elapsed()), e.time().extra(), kind,
                    own ? null : e.player() == null ? null : e.player().id(),
                    e.player() == null ? null : e.player().name(),
                    own || e.assist() == null ? null : e.assist().id(),
                    own || e.assist() == null ? null : e.assist().name()));
        }
    }

    private static boolean scoreMatches(List<ApiFootballModels.EventEntry> goals, long home, boolean ownIsBeneficiary,
                                        FixtureEntry f) {
        int h = 0, a = 0;
        for (var e : goals) {
            boolean own = e.detail().toLowerCase().contains("own");
            boolean forHome = e.team().id() == home;
            if (own && !ownIsBeneficiary) forHome = !forHome;
            if (forHome) h++; else a++;
        }
        return f.goals() != null && Integer.valueOf(h).equals(f.goals().home()) && Integer.valueOf(a).equals(f.goals().away());
    }

    // ------------------------------------------------------------------ Utilitaires de transformation

    private Team upsertTeam(TeamRef ref) {
        Team team = teams.findById(ref.id()).orElseGet(() -> new Team(ref.id(), ref.name(), ref.logo()));
        team.setName(ref.name());
        team.setLogo(ref.logo());
        return teams.save(team);
    }

    private League upsertLeague(LeagueRef ref) {
        return leagues.findById(ref.id()).orElseGet(() -> leagues.save(new League(ref.id(), ref.name(), ref.country(), false)));
    }

    private static StatBlock toBlock(StatEntry s) {
        var b = StatBlock.builder();
        if (s.games() != null) b.minutes(s.games().minutes());
        if (s.goals() != null) b.goals(s.goals().total()).assists(s.goals().assists());
        if (s.shots() != null) b.shots(s.shots().total()).shotsOn(s.shots().on());
        if (s.passes() != null) b.passes(s.passes().total()).keyPasses(s.passes().key());
        if (s.dribbles() != null) b.dribblesAttempted(s.dribbles().attempts()).dribblesSuccess(s.dribbles().success());
        if (s.tackles() != null) b.tackles(s.tackles().total()).interceptions(s.tackles().interceptions());
        if (s.duels() != null) b.duels(s.duels().total()).duelsWon(s.duels().won());
        if (s.fouls() != null) b.foulsDrawn(s.fouls().drawn());
        if (s.penalty() != null) b.penaltiesWon(s.penalty().won());
        return b.build();
    }

    static Integer parsePercent(String v) {
        if (v == null) return null;
        String digits = v.replaceAll("[^0-9]", "");
        return digits.isEmpty() ? null : Integer.parseInt(digits);
    }

    static Double parseDouble(String v) {
        if (v == null || v.isBlank()) return null;
        try {
            return Double.parseDouble(v.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Instant parseInstant(String iso) {
        return iso == null ? null : OffsetDateTime.parse(iso).toInstant();
    }

    private static int nz(Integer v) {
        return v == null ? 0 : v;
    }

    private static String join(String a, String b) {
        List<String> parts = new ArrayList<>();
        if (a != null && !a.isBlank()) parts.add(a);
        if (b != null && !b.isBlank()) parts.add(b);
        return parts.isEmpty() ? null : String.join(" ", parts);
    }

    private ImportReport report(String message, int requestsBefore, int imported, int pending) {
        return new ImportReport(message, api.requestsMade() - requestsBefore, api.remainingToday(), imported, pending);
    }

    /** Utilise par le controleur pour afficher un resume. */
    public Map<String, Object> quota() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("requestsThisRun", api.requestsMade());
        m.put("remainingToday", api.remainingToday());
        return m;
    }
}

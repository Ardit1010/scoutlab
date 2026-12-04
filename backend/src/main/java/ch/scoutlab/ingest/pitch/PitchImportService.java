package ch.scoutlab.ingest.pitch;

import ch.scoutlab.config.ScoutlabProperties;
import ch.scoutlab.domain.ExternalRef;
import ch.scoutlab.domain.Fixture;
import ch.scoutlab.domain.League;
import ch.scoutlab.domain.MatchEvent;
import ch.scoutlab.domain.Player;
import ch.scoutlab.domain.PlayerMatchStat;
import ch.scoutlab.domain.Position;
import ch.scoutlab.domain.Standing;
import ch.scoutlab.domain.StatBlock;
import ch.scoutlab.domain.Team;
import ch.scoutlab.domain.TeamMatchStat;
import ch.scoutlab.ingest.DatasetService;
import ch.scoutlab.ingest.ImportService.ImportReport;
import ch.scoutlab.ingest.pitch.PitchApiClient.PitchApiException;
import ch.scoutlab.repository.ExternalRefRepository;
import ch.scoutlab.repository.FixtureRepository;
import ch.scoutlab.repository.LeagueRepository;
import ch.scoutlab.repository.MatchEventRepository;
import ch.scoutlab.repository.PlayerMatchStatRepository;
import ch.scoutlab.repository.PlayerRepository;
import ch.scoutlab.repository.StandingRepository;
import ch.scoutlab.repository.TeamMatchStatRepository;
import ch.scoutlab.repository.TeamRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Import depuis PitchAPI (saison precedente + saison en cours, gratuit, 15 000 requetes/jour).
 * Les equipes et joueurs deja connus via API-Football sont reconnus par leur nom (voir {@link Names})
 * et relies par {@link ExternalRef} : Pedri reste le meme joueur sur toutes les saisons.
 */
@Service
public class PitchImportService {

    private static final Logger log = LoggerFactory.getLogger(PitchImportService.class);
    static final String SOURCE = "PITCH";
    /** Les identifiants internes crees pour PitchAPI commencent ici (aucun risque de collision avec API-Football). */
    static final long ID_BASE = 9_000_000_000L;

    /** Competitions suivies : identifiant interne (celui d'API-Football) <-> identifiant PitchAPI. */
    record Comp(long localId, String pitchId, String name, String country, boolean big5, boolean calendarYear) {
    }

    static final List<Comp> COMPS = List.of(
            new Comp(League.LA_LIGA, "l_0ErfuF", "La Liga", "Spain", true, false),
            new Comp(League.PREMIER_LEAGUE, "l_4WFCIZ", "Premier League", "England", true, false),
            new Comp(League.SERIE_A, "l_0ALvwF", "Serie A", "Italy", true, false),
            new Comp(League.BUNDESLIGA, "l_1Isor4", "Bundesliga", "Germany", true, false),
            new Comp(League.LIGUE_1, "l_3FJFUl", "Ligue 1", "France", true, false),
            new Comp(League.CHAMPIONS_LEAGUE, "l_0bfbkO", "UEFA Champions League", "World", false, false),
            new Comp(3, "l_38d9HA", "UEFA Europa League", "World", false, false),
            new Comp(203, "l_0S1uaf", "Super Lig", "Turkey", false, false),
            new Comp(1, "l_1XLtP0", "World Cup", "World", false, true));

    private final PitchApiClient api;
    private final DatasetService dataset;
    private final TransactionTemplate tx;
    private final ExternalRefRepository refs;
    private final LeagueRepository leagues;
    private final TeamRepository teams;
    private final PlayerRepository players;
    private final FixtureRepository fixtures;
    private final StandingRepository standings;
    private final PlayerMatchStatRepository matchStats;
    private final TeamMatchStatRepository teamMatchStats;
    private final MatchEventRepository matchEvents;
    private final ScoutlabProperties props;

    /** Listes de matchs deja telechargees (une competition + une saison = 1 requete). */
    private final Map<String, List<Map<String, Object>>> listCache = new ConcurrentHashMap<>();

    public PitchImportService(PitchApiClient api, DatasetService dataset, TransactionTemplate tx,
                              ExternalRefRepository refs, LeagueRepository leagues, TeamRepository teams,
                              PlayerRepository players, FixtureRepository fixtures, StandingRepository standings,
                              PlayerMatchStatRepository matchStats, TeamMatchStatRepository teamMatchStats,
                              MatchEventRepository matchEvents, ScoutlabProperties props) {
        this.api = api;
        this.dataset = dataset;
        this.tx = tx;
        this.refs = refs;
        this.leagues = leagues;
        this.teams = teams;
        this.players = players;
        this.fixtures = fixtures;
        this.standings = standings;
        this.matchStats = matchStats;
        this.teamMatchStats = teamMatchStats;
        this.matchEvents = matchEvents;
        this.props = props;
    }

    // ------------------------------------------------------------------ Classements (calcules a partir des resultats)

    /** Classement des 5 grands championnats, recalcule a partir des matchs joues (5 requetes). */
    public ImportReport importStandings(int season) {
        dataset.switchToRealData();
        int before = api.requestsMade();
        int count = 0;
        for (Comp comp : COMPS) {
            if (!comp.big5()) continue;
            List<Map<String, Object>> matches = matches(comp, season);
            count += tx.execute(st -> saveTable(comp, season, matches));
        }
        listCache.clear(); // le classement de la saison en cours change : on rechargera la prochaine fois
        return report("PitchAPI " + label(season) + " : " + count + " equipes classees.", before, count, 0);
    }

    private int saveTable(Comp comp, int season, List<Map<String, Object>> matches) {
        League league = ensureLeague(comp);
        Map<String, Map<String, Object>> teamJson = new HashMap<>();
        Map<String, int[]> table = new HashMap<>(); // points, difference, buts marques
        for (Map<String, Object> m : matches) {
            Integer sh = Json.integer(m, "score_home"), sa = Json.integer(m, "score_away");
            if (sh == null || sa == null) continue;
            Map<String, Object> home = Json.map(m.get("home_team")), away = Json.map(m.get("away_team"));
            teamJson.put(Json.str(home, "id"), home);
            teamJson.put(Json.str(away, "id"), away);
            int[] h = table.computeIfAbsent(Json.str(home, "id"), k -> new int[3]);
            int[] a = table.computeIfAbsent(Json.str(away, "id"), k -> new int[3]);
            h[0] += sh > sa ? 3 : sh.equals(sa) ? 1 : 0;
            a[0] += sa > sh ? 3 : sh.equals(sa) ? 1 : 0;
            h[1] += sh - sa;
            a[1] += sa - sh;
            h[2] += sh;
            a[2] += sa;
        }
        List<String> order = new ArrayList<>(table.keySet());
        order.sort((x, y) -> {
            int[] p = table.get(x), q = table.get(y);
            return p[0] != q[0] ? q[0] - p[0] : p[1] != q[1] ? q[1] - p[1] : q[2] - p[2];
        });
        List<Team> known = teams.findAll();
        for (int i = 0; i < order.size(); i++) {
            Team team = resolveTeam(teamJson.get(order.get(i)), comp, known);
            int rank = i + 1;
            Standing s = standings.findByLeagueIdAndSeasonAndTeamId(league.getId(), season, team.getId())
                    .orElseGet(() -> new Standing(league, season, team, rank));
            s.setRank(rank);
            standings.save(s);
        }
        return order.size();
    }

    // ------------------------------------------------------------------ Matchs d'un joueur

    /**
     * Importe tous les matchs de la saison du club du joueur (championnat + Coupe d'Europe)
     * et de sa selection (Coupe du monde). 4 requetes par match : detail, joueurs, buts, compositions.
     */
    public ImportReport importPlayerSeason(long playerId, int season) {
        dataset.switchToRealData();
        int before = api.requestsMade();
        Player player = tx.execute(st -> players.findWithTeam(playerId).orElse(null));
        if (player == null || player.getTeam() == null) {
            return report("Joueur inconnu ou sans equipe : importez-le d'abord via la recherche.", before, 0, 0);
        }
        return importMatchesOf(player.getTeam(), player.getNationalTeam(), season, before);
    }

    /**
     * Importe tous les matchs d'une EQUIPE sur une saison (championnat + Coupes d'Europe) :
     * tous ses joueurs deviennent comparables. L'equipe est ensuite suivie (mise a jour chaque nuit).
     */
    public ImportReport importTeamSeason(long teamId, int season) {
        dataset.switchToRealData();
        int before = api.requestsMade();
        Team team = tx.execute(st -> {
            Team t = teams.findById(teamId).orElse(null);
            if (t != null) {
                t.setFollowed(true);
                if (t.getDomesticLeague() != null) t.getDomesticLeague().getId(); // charge la competition
            }
            return t;
        });
        if (team == null) return report("Equipe inconnue : " + teamId, before, 0, 0);
        ImportReport r = importMatchesOf(team, null, season, before);
        return new ImportReport(team.getName() + " - " + r.message(), r.requestsUsed(), null, r.imported(), r.pending());
    }

    /** Equipes d'un championnat (classement de la saison la plus recente), pour le bouton "Importer une equipe". */
    public List<Standing> teamsOf(long leagueId) {
        int season = props.effectiveSeason();
        return tx.execute(st -> {
            List<Standing> list = standings.findTable(leagueId, season);
            list.forEach(s -> s.getTeam().getName()); // charge les equipes avant la fin de la transaction
            return list;
        });
    }

    /** Equipes suivies, mises a jour chaque nuit. */
    public List<Long> followedTeams() {
        return tx.execute(st -> teams.findByFollowedTrue().stream().map(Team::getId).toList());
    }

    private ImportReport importMatchesOf(Team club, Team national, int season, int before) {
        record Todo(Comp comp, Map<String, Object> match) {
        }
        List<Todo> todo = new ArrayList<>();
        try {
            Set<String> seen = new LinkedHashSet<>();
            List<Comp> clubComps = new ArrayList<>();
            COMPS.stream().filter(c -> club.getDomesticLeague() != null && c.localId() == club.getDomesticLeague().getId())
                    .findFirst().ifPresent(clubComps::add);
            clubComps.add(comp(League.CHAMPIONS_LEAGUE));
            clubComps.add(comp(3));
            for (Comp c : clubComps) collect(c, season, club, seen, todo, Todo::new);
            if (national != null) collect(comp(1), season, national, seen, todo, Todo::new);
        } catch (PitchApiException e) {
            return report(label(season) + " : " + e.getMessage(), before, 0, 1);
        }

        int done = 0;
        try {
            for (Todo t : todo) {
                String id = Json.str(t.match(), "id");
                Map<String, Object> detail = api.match(id);
                List<Map<String, Object>> lineup = playersOf(api.matchPlayers(id));
                List<Map<String, Object>> events = api.matchEvents(id);
                Map<String, Object> lineups = api.lineups(id);
                tx.executeWithoutResult(st -> saveMatch(t.comp(), season, t.match(), detail, lineup, events, lineups));
                done++;
                if (done % 10 == 0) log.info("PitchAPI {} : {}/{} matchs importes", label(season), done, todo.size());
            }
        } catch (PitchApiException e) {
            return report(label(season) + " (PitchAPI) : " + e.getMessage(), before, done, todo.size() - done);
        }
        return report("Saison " + label(season) + " (PitchAPI) : " + done + " nouveaux matchs importes.", before, done, 0);
    }

    private interface TodoFactory<T> {
        T create(Comp comp, Map<String, Object> match);
    }

    /** Ajoute les matchs de la competition ou joue l'equipe (en la reconnaissant par son nom si besoin). */
    private <T> void collect(Comp comp, int season, Team team, Set<String> seen, List<T> todo, TodoFactory<T> factory) {
        List<Map<String, Object>> list = matches(comp, season);
        String pitchTeamId = tx.execute(st -> refs.findFirstBySourceAndKindAndLocalId(SOURCE, ExternalRef.Kind.TEAM.name(), team.getId())
                .map(ExternalRef::getExternalId).orElse(null));
        if (pitchTeamId == null) {
            pitchTeamId = list.stream()
                    .flatMap(m -> java.util.stream.Stream.of(Json.map(m.get("home_team")), Json.map(m.get("away_team"))))
                    .filter(tj -> Names.same(Json.str(tj, "name"), team.getName()))
                    .map(tj -> Json.str(tj, "id")).findFirst().orElse(null);
            if (pitchTeamId == null) return; // equipe absente de cette competition cette saison
            String pid = pitchTeamId;
            tx.executeWithoutResult(st -> {
                if (refs.findBySourceAndKindAndExternalId(SOURCE, ExternalRef.Kind.TEAM.name(), pid).isEmpty()) {
                    refs.save(new ExternalRef(SOURCE, ExternalRef.Kind.TEAM, pid, team.getId()));
                }
            });
        }
        for (Map<String, Object> m : list) {
            String id = Json.str(m, "id");
            boolean involved = pitchTeamId.equals(Json.str(Json.map(m.get("home_team")), "id"))
                    || pitchTeamId.equals(Json.str(Json.map(m.get("away_team")), "id"));
            if (!involved || !seen.add(id)) continue;
            boolean already = refs.findBySourceAndKindAndExternalId(SOURCE, ExternalRef.Kind.FIXTURE.name(), id).isPresent();
            if (!already) todo.add(factory.create(comp, m));
        }
    }

    private void saveMatch(Comp comp, int season, Map<String, Object> m, Map<String, Object> detail,
                           List<Map<String, Object>> lineup, List<Map<String, Object>> events, Map<String, Object> lineups) {
        String pitchId = Json.str(m, "id");
        if (refs.findBySourceAndKindAndExternalId(SOURCE, ExternalRef.Kind.FIXTURE.name(), pitchId).isPresent()) return;
        League league = ensureLeague(comp);
        List<Team> known = teams.findAll();
        Map<String, Object> homeJson = Json.map(m.get("home_team")), awayJson = Json.map(m.get("away_team"));
        Team home = resolveTeam(homeJson, comp, known), away = resolveTeam(awayJson, comp, known);
        Integer scoreHome = Json.integer(m, "score_home"), scoreAway = Json.integer(m, "score_away");
        String round = cupRound(comp, Json.str(detail, "round_name"));
        Fixture fixture = fixtures.save(new Fixture(newLocalId(ExternalRef.Kind.FIXTURE), kickoff(m), season, round,
                league, home, away, scoreHome, scoreAway));
        refs.save(new ExternalRef(SOURCE, ExternalRef.Kind.FIXTURE, pitchId, fixture.getId()));

        Map<String, Position> positions = positions(lineups);
        Map<Long, int[]> teamTotals = new LinkedHashMap<>(); // passes, passes cles, tirs
        Map<String, Team> bySide = Map.of(Json.str(homeJson, "id"), home, Json.str(awayJson, "id"), away);
        for (Map<String, Object> entry : lineup) {
            Map<String, Map<String, Object>> st = flatten(entry);
            int minutes = value(st, "minutes_played");
            if (minutes <= 0) continue;
            Team team = bySide.get(Json.str(entry, "team_id"));
            if (team == null) continue;
            Map<String, Object> pj = Json.map(entry.get("player"));
            Player player = resolvePlayer(pj, team, comp.calendarYear());
            int passesTotal = total(st, "accurate_passes"), passesOk = value(st, "accurate_passes");
            StatBlock block = StatBlock.builder()
                    .minutes(minutes)
                    .goals(value(st, "goals"))
                    .assists(value(st, "assists"))
                    .shots(value(st, "total_shots"))
                    .shotsOn(value(st, "ShotsOnTarget"))
                    .passes(passesTotal)
                    .keyPasses(value(st, "chances_created"))
                    .dribblesAttempted(total(st, "dribbles_succeeded"))
                    .dribblesSuccess(value(st, "dribbles_succeeded"))
                    .tackles(value(st, "matchstats.headers.tackles"))
                    .interceptions(value(st, "interceptions"))
                    .duels(value(st, "duel_won") + value(st, "duel_lost"))
                    .duelsWon(value(st, "duel_won"))
                    .foulsDrawn(value(st, "was_fouled"))
                    .penaltiesWon(value(st, "penalties_won"))
                    .build();
            Double rating = doubleValue(st, "rating_title");
            Integer accuracy = passesTotal > 0 ? (int) Math.round(100.0 * passesOk / passesTotal) : null;
            matchStats.save(new PlayerMatchStat(player, fixture, team, positions.get(Json.str(pj, "id")), rating, accuracy, block));
            int[] tt = teamTotals.computeIfAbsent(team.getId(), k -> new int[3]);
            tt[0] += passesTotal;
            tt[1] += block.getKeyPasses();
            tt[2] += block.getShots();
        }
        teamTotals.forEach((teamId, tt) -> teamMatchStats.save(
                new TeamMatchStat(fixture, teamId.equals(home.getId()) ? home : away, tt[0], tt[1], tt[2])));

        saveGoals(fixture, events, Json.str(homeJson, "id"), home, away, scoreHome, scoreAway);
    }

    /**
     * Buts avec leur minute. Pour un but contre son camp, on garde le sens qui redonne le score final.
     * PitchAPI ne donne pas le passeur : seuls les buteurs sont relies aux moments.
     */
    private void saveGoals(Fixture fixture, List<Map<String, Object>> events, String homePitchId, Team home, Team away,
                           Integer scoreHome, Integer scoreAway) {
        List<Map<String, Object>> goals = events.stream().filter(e -> "goal".equals(Json.str(e, "event_type"))).toList();
        boolean ownIsBeneficiary = scoreMatches(goals, homePitchId, true, scoreHome, scoreAway)
                || !scoreMatches(goals, homePitchId, false, scoreHome, scoreAway);
        for (Map<String, Object> g : goals) {
            boolean own = Json.bool(g, "is_own_goal");
            boolean forHome = homePitchId.equals(Json.str(g, "team_id"));
            if (own && !ownIsBeneficiary) forHome = !forHome;
            Map<String, Object> pj = Json.map(g.get("player"));
            Long scorer = own ? null : refs.findBySourceAndKindAndExternalId(SOURCE, ExternalRef.Kind.PLAYER.name(), Json.str(pj, "id"))
                    .map(ExternalRef::getLocalId).orElse(null);
            Integer minute = Json.integer(g, "minute"), added = Json.integer(g, "minute_added");
            MatchEvent.Kind kind = own ? MatchEvent.Kind.OWN_GOAL
                    : Json.bool(g, "is_penalty") ? MatchEvent.Kind.PENALTY_GOAL : MatchEvent.Kind.GOAL;
            matchEvents.save(new MatchEvent(fixture, forHome ? home.getId() : away.getId(), minute == null ? 0 : minute,
                    added == null || added == 0 ? null : added, kind, scorer, Json.str(pj, "name"), null, null));
        }
    }

    private static boolean scoreMatches(List<Map<String, Object>> goals, String homeId, boolean ownIsBeneficiary,
                                        Integer scoreHome, Integer scoreAway) {
        int h = 0, a = 0;
        for (Map<String, Object> g : goals) {
            boolean forHome = homeId.equals(Json.str(g, "team_id"));
            if (Json.bool(g, "is_own_goal") && !ownIsBeneficiary) forHome = !forHome;
            if (forHome) h++; else a++;
        }
        return Objects.equals(scoreHome, h) && Objects.equals(scoreAway, a);
    }

    /**
     * Poste de chaque joueur dans ce match, d'apres les LIGNES de la formation : la 1re ligne est le gardien,
     * la 2e la defense, la derniere l'attaque, toutes celles entre les deux le milieu
     * (un milieu defensif d'un 4-2-3-1 reste donc un milieu).
     */
    static Map<String, Position> positions(Map<String, Object> lineups) {
        Map<String, Position> out = new HashMap<>();
        for (String side : List.of("home", "away")) {
            Map<String, Object> s = Json.map(lineups.get(side));
            List<Map<String, Object>> starters = Json.list(s.get("starters"));
            List<Double> lines = starters.stream().map(p -> Json.dbl(p, "pitch_x")).filter(Objects::nonNull)
                    .map(x -> Math.round(x * 20) / 20.0) // regroupe les joueurs d'une meme ligne
                    .distinct().sorted().toList();
            for (Map<String, Object> p : starters) {
                Double x = Json.dbl(p, "pitch_x");
                if (x == null || lines.size() < 3) continue;
                int line = lines.indexOf(Math.round(x * 20) / 20.0);
                Position pos = line == 0 ? Position.GOALKEEPER : line == 1 ? Position.DEFENDER
                        : line == lines.size() - 1 ? Position.ATTACKER : Position.MIDFIELDER;
                out.put(Json.str(p, "player_id"), pos);
            }
            for (String benchKey : List.of("bench", "substitutes", "subs")) {
                for (Map<String, Object> p : Json.list(s.get(benchKey))) {
                    Integer pos = Json.integer(p, "position_id");
                    if (pos == null) continue;
                    Position position = switch (pos) {
                        case 0 -> Position.GOALKEEPER;
                        case 1 -> Position.DEFENDER;
                        case 2 -> Position.MIDFIELDER;
                        case 3 -> Position.ATTACKER;
                        default -> null;
                    };
                    if (position != null) out.putIfAbsent(Json.str(p, "player_id"), position);
                }
            }
        }
        return out;
    }

    /**
     * Supprime les matchs venant de PitchAPI (pour les reimporter apres une correction).
     * Les joueurs, equipes et classements sont conserves ; les donnees API-Football ne sont pas touchees.
     */
    public int purgeImportedMatches() {
        return tx.execute(st -> {
            List<Long> ids = refs.findBySourceAndKind(SOURCE, ExternalRef.Kind.FIXTURE.name()).stream()
                    .map(ExternalRef::getLocalId).toList();
            if (ids.isEmpty()) return 0;
            matchEvents.deleteByFixtureIds(ids);
            teamMatchStats.deleteByFixtureIds(ids);
            matchStats.deleteByFixtureIds(ids);
            fixtures.deleteAllByIdInBatch(ids);
            refs.deleteBySourceAndKind(SOURCE, ExternalRef.Kind.FIXTURE.name());
            // Les correspondances joueurs sont refaites a l'import ; les joueurs crees par PitchAPI
            // qui n'ont plus de matchs sont supprimes (evite les doublons)
            refs.deleteBySourceAndKind(SOURCE, ExternalRef.Kind.PLAYER.name());
            players.deleteOrphansFrom(ID_BASE);
            listCache.clear();
            return ids.size();
        });
    }

    /**
     * PitchAPI numerote aussi les journees de la phase de ligue des Coupes d'Europe ("3") :
     * hors championnat national, un simple numero devient "League Stage - 3" (ou "Group Stage - 3").
     */
    static String cupRound(Comp comp, String round) {
        if (round == null || !round.trim().matches("^\\d+$")) return round;
        boolean domestic = comp.big5() || comp.localId() == 203;
        if (domestic) return round;
        return (comp.calendarYear() ? "Group Stage - " : "League Stage - ") + round.trim();
    }

    /** Corrige les matchs deja importes avant {@link #cupRound} (journees de C1/C3 lues comme du championnat). */
    public int fixCupRounds() {
        return tx.execute(st -> {
            int fixed = 0;
            for (ExternalRef ref : refs.findBySourceAndKind(SOURCE, ExternalRef.Kind.FIXTURE.name())) {
                Fixture f = fixtures.findById(ref.getLocalId()).orElse(null);
                if (f == null) continue;
                Comp comp = COMPS.stream().filter(c -> c.localId() == f.getCompetition().getId()).findFirst().orElse(null);
                if (comp == null) continue;
                String fixedRound = cupRound(comp, f.getRound());
                if (fixedRound != null && !fixedRound.equals(f.getRound())) {
                    f.setRound(fixedRound);
                    fixed++;
                }
            }
            return fixed;
        });
    }

    // ------------------------------------------------------------------ Correspondance des identifiants

    /** Equipe PitchAPI -> equipe interne : deja reliee, reconnue par son nom, ou creee. */
    private Team resolveTeam(Map<String, Object> json, Comp comp, List<Team> known) {
        String pid = Json.str(json, "id");
        String name = Json.str(json, "name");
        Team team = refs.findBySourceAndKindAndExternalId(SOURCE, ExternalRef.Kind.TEAM.name(), pid)
                .flatMap(r -> teams.findById(r.getLocalId())).orElse(null);
        if (team == null) {
            team = known.stream().filter(t -> Names.same(t.getName(), name))
                    .sorted((a, b) -> Boolean.compare(b.getId() < ID_BASE, a.getId() < ID_BASE)) // preferer API-Football
                    .findFirst()
                    .orElseGet(() -> {
                        Team created = teams.save(new Team(newLocalId(ExternalRef.Kind.TEAM), name, Json.str(json, "image_url")));
                        known.add(created);
                        return created;
                    });
            refs.save(new ExternalRef(SOURCE, ExternalRef.Kind.TEAM, pid, team.getId()));
        }
        if (comp.big5() && team.getDomesticLeague() == null) team.setDomesticLeague(leagues.getReferenceById(comp.localId()));
        if (team.getLogo() == null) team.setLogo(Json.str(json, "image_url"));
        return team;
    }

    /** Joueur PitchAPI -> joueur interne : deja relie, reconnu par son nom dans la meme equipe, ou cree. */
    private Player resolvePlayer(Map<String, Object> json, Team team, boolean nationalTeam) {
        String pid = Json.str(json, "id");
        String name = Json.str(json, "name");
        var ref = refs.findBySourceAndKindAndExternalId(SOURCE, ExternalRef.Kind.PLAYER.name(), pid);
        if (ref.isPresent()) {
            Player p = players.findById(ref.get().getLocalId()).orElse(null);
            if (p != null) return p;
        }
        Player player = players.findByAnyTeam(team.getId()).stream()
                .filter(p -> Names.same(p.getName(), name) || Names.same(p.getFullName(), name))
                .findFirst()
                // Pas trouve dans cette equipe (ex. vu d'abord en club, maintenant en selection) :
                // si UN SEUL joueur de la base porte ce nom, c'est lui
                .or(() -> {
                    List<Player> sameName = players.findBySearchNameContaining(Names.normalize(name).split(" ")[0]).stream()
                            .filter(p -> Names.same(p.getName(), name) || Names.same(p.getFullName(), name))
                            .toList();
                    return sameName.size() == 1 ? java.util.Optional.of(sameName.get(0)) : java.util.Optional.empty();
                })
                .map(p -> {
                    // On complete ce qu'on apprend : son club ou sa selection
                    if (nationalTeam && p.getNationalTeam() == null) p.setNationalTeam(team);
                    if (!nationalTeam && p.getTeam() == null) p.setTeam(team);
                    if (p.getPhoto() == null) p.setPhoto(Json.str(json, "image_url"));
                    return p;
                })
                .orElseGet(() -> {
                    Player p = new Player(newLocalId(ExternalRef.Kind.PLAYER), name);
                    p.setPhoto(Json.str(json, "image_url"));
                    if (nationalTeam) p.setNationalTeam(team); else p.setTeam(team);
                    return players.save(p);
                });
        refs.save(new ExternalRef(SOURCE, ExternalRef.Kind.PLAYER, pid, player.getId()));
        return player;
    }

    private long newLocalId(ExternalRef.Kind kind) {
        Long max = refs.maxLocalId(kind.name());
        return max == null || max < ID_BASE ? ID_BASE + 1 : max + 1;
    }

    private League ensureLeague(Comp comp) {
        return leagues.findById(comp.localId())
                .orElseGet(() -> leagues.save(new League(comp.localId(), comp.name(), comp.country(), comp.big5())));
    }

    // ------------------------------------------------------------------ Utilitaires

    private List<Map<String, Object>> matches(Comp comp, int season) {
        if (!comp.calendarYear()) {
            return listCache.computeIfAbsent(comp.pitchId() + "|" + season,
                    k -> api.leagueMatches(comp.pitchId(), season + "/" + (season + 1)));
        }
        // Competition sur une annee civile (Coupe du monde) : on garde les matchs dont la date tombe dans la saison
        List<Map<String, Object>> out = new ArrayList<>();
        for (int year : List.of(season, season + 1)) {
            List<Map<String, Object>> list = listCache.computeIfAbsent(comp.pitchId() + "|" + year, k -> {
                try {
                    return api.leagueMatches(comp.pitchId(), String.valueOf(year));
                } catch (PitchApiException e) {
                    return List.of(); // pas d'edition cette annee-la
                }
            });
            list.stream().filter(m -> ScoutlabProperties.currentSeason(LocalDate.parse(Json.str(m, "date"))) == season)
                    .forEach(out::add);
        }
        return out;
    }

    private static Comp comp(long localId) {
        return COMPS.stream().filter(c -> c.localId() == localId).findFirst().orElseThrow();
    }

    private static List<Map<String, Object>> playersOf(List<Map<String, Object>> raw) {
        return raw == null ? List.of() : raw;
    }

    private static Instant kickoff(Map<String, Object> m) {
        String utc = Json.str(m, "time_utc");
        if (utc != null) return Instant.parse(utc);
        return LocalDate.parse(Json.str(m, "date")).atStartOfDay().toInstant(java.time.ZoneOffset.UTC);
    }

    /** Toutes les stats d'un joueur, quel que soit leur groupe : cle -> {type, value, total}. */
    static Map<String, Map<String, Object>> flatten(Map<String, Object> entry) {
        Map<String, Map<String, Object>> out = new HashMap<>();
        for (Map<String, Object> group : Json.list(entry.get("stats"))) {
            Json.map(group.get("stats")).values().forEach(v -> {
                Map<String, Object> s = Json.map(v);
                String key = Json.str(s, "key");
                if (key != null && !key.isBlank()) out.putIfAbsent(key, Json.map(s.get("stat")));
            });
        }
        return out;
    }

    private static int value(Map<String, Map<String, Object>> st, String key) {
        Map<String, Object> s = st.get(key);
        return s == null || !(s.get("value") instanceof Number n) ? 0 : n.intValue();
    }

    private static int total(Map<String, Map<String, Object>> st, String key) {
        Map<String, Object> s = st.get(key);
        return s == null || !(s.get("total") instanceof Number n) ? 0 : n.intValue();
    }

    private static Double doubleValue(Map<String, Map<String, Object>> st, String key) {
        Map<String, Object> s = st.get(key);
        return s == null || !(s.get("value") instanceof Number n) ? null : Math.round(n.doubleValue() * 100) / 100.0;
    }

    private static String label(int season) {
        return season + "/" + (season + 1);
    }

    private ImportReport report(String message, int requestsBefore, int imported, int pending) {
        return new ImportReport(message, api.requestsMade() - requestsBefore, null, imported, pending);
    }
}

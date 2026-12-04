package ch.scoutlab.ingest;

import ch.scoutlab.analytics.Stage;
import ch.scoutlab.config.ScoutlabProperties;
import ch.scoutlab.domain.Fixture;
import ch.scoutlab.domain.League;
import ch.scoutlab.domain.MatchEvent;
import ch.scoutlab.domain.Player;
import ch.scoutlab.domain.PlayerMatchStat;
import ch.scoutlab.domain.PlayerSeasonStat;
import ch.scoutlab.domain.Position;
import ch.scoutlab.domain.Standing;
import ch.scoutlab.domain.StatBlock;
import ch.scoutlab.domain.Team;
import ch.scoutlab.domain.TeamMatchStat;
import ch.scoutlab.repository.FixtureRepository;
import ch.scoutlab.repository.LeagueRepository;
import ch.scoutlab.repository.MatchEventRepository;
import ch.scoutlab.repository.PlayerMatchStatRepository;
import ch.scoutlab.repository.PlayerRepository;
import ch.scoutlab.repository.PlayerSeasonStatRepository;
import ch.scoutlab.repository.StandingRepository;
import ch.scoutlab.repository.TeamMatchStatRepository;
import ch.scoutlab.repository.TeamRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Genere un jeu de donnees de DEMONSTRATION FICTIF, sur plusieurs saisons, pour utiliser l'app sans cle API.
 * Les noms des joueurs, clubs et competitions sont reels ; les scores et toutes les statistiques sont inventes.
 * L'interface affiche un bandeau "donnees fictives". Ids negatifs = jamais de collision avec API-Football.
 *
 * Par saison : 38 journees de Liga, Ligue des champions (phase de groupes/ligue puis elimination directe),
 * Supercoupe (demi + finale), Coupe du Roi, Ligue des nations. Soit 3 a 5 Clasicos par saison.
 */
@Component
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final long BARCA = -101, REAL = -102;

    /**
     * Profil type par 90 minutes d'un joueur de demo.
     *
     * @param attackerShare part des matchs joues comme attaquant / ailier (le reste au milieu)
     */
    private record Profile(double goals, double assists, double shots, double shotsOnRatio, double keyPasses,
                           double passes, double dribbles, double dribbleRate, double tackles, double interceptions,
                           double duelsWon, double duelRate, double foulsDrawn, double penaltiesWon,
                           int passAccuracy, double rating, double playProbability, double startProbability,
                           double attackerShare) {
    }

    /** @param fromSeason premiere saison du joueur dans ce club (Guler et Bellingham : 2023) */
    private record DemoPlayer(long id, String name, String fullName, LocalDate birth, String nationality,
                              Team team, Team nationalTeam, int fromSeason, Profile profile) {
    }

    /** Un but a placer : minute, equipe, et [buteur, passeur] (null = coequipier non suivi). */
    private record Slot(int minute, Integer extra, Team team, Long[] scorerAndAssist) {
    }

    private final ScoutlabProperties props;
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

    private Random rnd;
    private long nextFixtureId;
    private LocalDate today;

    // Equipes et competitions creees une fois pour toutes les saisons
    private final Map<String, Team> t = new HashMap<>();
    private List<Team> ligaTeams;
    private League liga, ucl, supercopa, copa, nationsLeague;

    public DemoDataSeeder(ScoutlabProperties props, DatasetService dataset, TransactionTemplate tx,
                          LeagueRepository leagues, TeamRepository teams, StandingRepository standings,
                          PlayerRepository players, FixtureRepository fixtures,
                          PlayerMatchStatRepository matchStats, PlayerSeasonStatRepository seasonStats,
                          TeamMatchStatRepository teamMatchStats, MatchEventRepository matchEvents) {
        this.props = props;
        this.dataset = dataset;
        this.tx = tx;
        this.leagues = leagues;
        this.teams = teams;
        this.standings = standings;
        this.players = players;
        this.fixtures = fixtures;
        this.matchStats = matchStats;
        this.seasonStats = seasonStats;
        this.teamMatchStats = teamMatchStats;
        this.matchEvents = matchEvents;
    }

    @Override
    public void run(ApplicationArguments args) {
        dataset.ensureCoreLeagues();
        // Joueurs enregistres avant l'ajout de la recherche sans accents : on calcule leur index
        tx.executeWithoutResult(st -> players.findBySearchNameIsNull().forEach(Player::indexForSearch));
        if (props.demoData() && DatasetService.EMPTY.equals(dataset.current()) && players.count() == 0) {
            seed();
        }
    }

    public void seed() {
        tx.executeWithoutResult(st -> doSeed());
        dataset.set(DatasetService.DEMO);
        log.info("Donnees de demonstration chargees (statistiques fictives).");
    }

    private void doSeed() {
        rnd = new Random(11);
        nextFixtureId = -1000;
        today = LocalDate.now();
        t.clear();
        dataset.ensureCoreLeagues();
        List<Integer> seasons = props.seasonList();

        liga = leagues.getReferenceById(League.LA_LIGA);
        ucl = leagues.getReferenceById(League.CHAMPIONS_LEAGUE);
        supercopa = leagues.save(new League(-301L, "Supercopa de Espana", "Spain", false));
        copa = leagues.save(new League(-303L, "Copa del Rey", "Spain", false));
        nationsLeague = leagues.save(new League(-302L, "UEFA Nations League", "World", false));

        // --- Equipes
        String[] ligaNames = {"Barcelona", "Real Madrid", "Atletico Madrid", "Athletic Club", "Villarreal", "Real Betis",
                "Celta Vigo", "Rayo Vallecano", "Osasuna", "Mallorca", "Real Sociedad", "Valencia", "Getafe",
                "Espanyol", "Alaves", "Girona", "Sevilla", "Las Palmas", "Leganes", "Valladolid"};
        ligaTeams = new ArrayList<>();
        for (int i = 0; i < ligaNames.length; i++) {
            ligaTeams.add(team(-101 - i, ligaNames[i], League.LA_LIGA));
        }
        team(-201, "Liverpool", League.PREMIER_LEAGUE);
        team(-202, "Arsenal", League.PREMIER_LEAGUE);
        team(-211, "Manchester City", League.PREMIER_LEAGUE);
        team(-203, "Aston Villa", League.PREMIER_LEAGUE);
        team(-204, "Inter", League.SERIE_A);
        team(-205, "Bayern Munich", League.BUNDESLIGA);
        team(-206, "Borussia Dortmund", League.BUNDESLIGA);
        team(-207, "Paris Saint-Germain", League.LIGUE_1);
        team(-208, "Benfica", null);
        team(-209, "Club Brugge", null);
        team(-210, "Celtic", null);
        team(-212, "Porto", null);
        String[] nations = {"Spain", "France", "England", "Germany", "Netherlands", "Turkiye", "Wales", "Denmark",
                "Switzerland", "Iceland"};
        for (int i = 0; i < nations.length; i++) team(-401 - i, nations[i], null);

        // --- Joueurs compares (stats FICTIVES generees a partir d'un profil type)
        int first = seasons.get(0);
        int last = seasons.get(seasons.size() - 1);
        int arrival = Math.max(first, last - 1); // Guler / Bellingham arrivent au Real pour les 2 dernieres saisons
        List<DemoPlayer> demoPlayers = List.of(
                new DemoPlayer(-1, "Pedri", "Pedro Gonzalez Lopez", LocalDate.of(2002, 11, 25), "Spain",
                        t.get("Barcelona"), t.get("Spain"), first,
                        new Profile(0.14, 0.2, 1.3, 0.35, 2.0, 70, 2.0, 0.65, 1.7, 0.7, 4.5, 0.55, 1.9, 0.02,
                                90, 7.4, 0.85, 0.95, 0.05)),
                new DemoPlayer(-2, "A. Guler", "Arda Guler", LocalDate.of(2005, 2, 25), "Turkiye",
                        t.get("Real Madrid"), t.get("Turkiye"), arrival,
                        new Profile(0.38, 0.28, 2.7, 0.4, 2.1, 42, 2.0, 0.5, 0.9, 0.3, 3.2, 0.45, 1.3, 0.04,
                                84, 7.1, 0.75, 0.6, 0.45)),
                new DemoPlayer(-3, "J. Bellingham", "Jude Bellingham", LocalDate.of(2003, 6, 29), "England",
                        t.get("Real Madrid"), t.get("England"), arrival,
                        new Profile(0.35, 0.2, 2.2, 0.42, 1.6, 45, 1.8, 0.55, 1.4, 0.4, 6.0, 0.55, 2.3, 0.06,
                                86, 7.2, 0.88, 0.95, 0.3)),
                new DemoPlayer(-4, "F. de Jong", "Frenkie de Jong", LocalDate.of(1997, 5, 12), "Netherlands",
                        t.get("Barcelona"), t.get("Netherlands"), first,
                        new Profile(0.05, 0.1, 0.6, 0.35, 0.9, 75, 1.5, 0.8, 1.4, 0.8, 4.0, 0.6, 1.1, 0.0,
                                92, 7.1, 0.7, 0.85, 0.0)));
        Map<Long, Player> playerEntities = new HashMap<>();
        for (DemoPlayer dp : demoPlayers) {
            Player p = new Player(dp.id(), dp.name());
            p.setFullName(dp.fullName());
            p.setBirthDate(dp.birth());
            p.setNationality(dp.nationality());
            p.setTeam(dp.team());
            p.setNationalTeam(dp.nationalTeam());
            p.setFollowed(true);
            playerEntities.put(dp.id(), players.save(p));
        }
        List<Player> poolMid = new ArrayList<>(), poolAtt = new ArrayList<>();
        for (int i = 1; i <= 45; i++) poolMid.add(poolPlayer(-5000L - i, "Milieu demo", i, Position.MIDFIELDER));
        for (int i = 1; i <= 35; i++) poolAtt.add(poolPlayer(-6000L - i, "Attaquant demo", i, Position.ATTACKER));

        // --- Saison par saison
        Map<Fixture, List<PlayerMatchStat>> statsByFixture = new LinkedHashMap<>();
        Map<Long, Map<Position, Integer>> mainPositions = new HashMap<>();
        for (int idx = 0; idx < seasons.size(); idx++) {
            int s = seasons.get(idx);
            seedStandings(s, idx);
            Map<Long, List<Fixture>> byTeam = new HashMap<>();
            buildLigaSchedule(s, byTeam);
            championsLeague(s, t.get("Barcelona"), new int[]{2, 2, 3}[idx % 3], byTeam);
            championsLeague(s, t.get("Real Madrid"), new int[]{3, 4, 2}[idx % 3], byTeam);
            supercopa(s, byTeam);
            copaDelRey(s, idx, byTeam);
            nationsLeague(s, byTeam);

            for (DemoPlayer dp : demoPlayers) {
                if (s < dp.fromSeason()) continue;
                Player p = playerEntities.get(dp.id());
                List<PlayerMatchStat> ligaMatches = new ArrayList<>();
                List<Fixture> all = new ArrayList<>(byTeam.getOrDefault(dp.team().getId(), List.of()));
                all.addAll(byTeam.getOrDefault(dp.nationalTeam().getId(), List.of()));
                for (Fixture f : all) {
                    boolean clubMatch = f.getHomeTeam().getId().equals(dp.team().getId())
                            || f.getAwayTeam().getId().equals(dp.team().getId());
                    PlayerMatchStat m = simulateMatch(p, f, clubMatch ? dp.team() : dp.nationalTeam(), dp.profile());
                    if (m == null) continue;
                    matchStats.save(m);
                    statsByFixture.computeIfAbsent(f, k -> new ArrayList<>()).add(m);
                    mainPositions.computeIfAbsent(dp.id(), k -> new EnumMap<>(Position.class))
                            .merge(m.getPosition(), m.getStats().getMinutes(), Integer::sum);
                    if (f.getCompetition().getId() == League.LA_LIGA) ligaMatches.add(m);
                }
                seasonStats.save(seasonFromMatches(p, dp.team(), s, ligaMatches));
            }
            for (Player p : poolMid) seasonStats.save(randomSeason(p, p.getTeam(), s, Position.MIDFIELDER));
            for (Player p : poolAtt) seasonStats.save(randomSeason(p, p.getTeam(), s, Position.ATTACKER));
        }

        // Poste principal de chaque joueur = celui ou il a le plus joue
        mainPositions.forEach((id, minutes) -> {
            Player p = playerEntities.get(id);
            minutes.entrySet().stream().max(Map.Entry.comparingByValue()).ifPresent(e -> p.setPosition(e.getKey()));
            players.save(p);
        });

        // Totaux d'equipe (influence) et deroulement des buts (moments) pour chaque match joue
        statsByFixture.forEach(this::simulateTeamTotalsAndGoals);
    }

    // ------------------------------------------------------------------ Equipes et classements

    private Team team(long id, String name, Long leagueId) {
        Team team = new Team(id, name, null);
        if (leagueId != null) team.setDomesticLeague(leagues.getReferenceById(leagueId));
        Team saved = teams.save(team);
        t.put(name, saved);
        return saved;
    }

    private Player poolPlayer(long id, String prefix, int i, Position pos) {
        Team team = ligaTeams.get(2 + rnd.nextInt(ligaTeams.size() - 2));
        Player p = new Player(id, String.format("%s %02d", prefix, i));
        p.setPosition(pos);
        p.setTeam(team);
        return players.save(p);
    }

    /** Classements de demo : ils changent d'une saison a l'autre (donc la liste des "grosses equipes" aussi). */
    private void seedStandings(int s, int idx) {
        List<Team> others = new ArrayList<>(ligaTeams.subList(2, ligaTeams.size()));
        Collections.shuffle(others, rnd);
        boolean barcaFirst = idx % 2 == 0;
        standing(League.LA_LIGA, s, t.get("Barcelona"), barcaFirst ? 1 : 2);
        standing(League.LA_LIGA, s, t.get("Real Madrid"), barcaFirst ? 2 : 1);
        for (int i = 0; i < others.size(); i++) standing(League.LA_LIGA, s, others.get(i), i + 3);

        int k = idx % 3;
        standing(League.PREMIER_LEAGUE, s, t.get("Liverpool"), new int[]{2, 3, 1}[k]);
        standing(League.PREMIER_LEAGUE, s, t.get("Manchester City"), new int[]{1, 1, 3}[k]);
        standing(League.PREMIER_LEAGUE, s, t.get("Arsenal"), new int[]{3, 2, 2}[k]);
        standing(League.PREMIER_LEAGUE, s, t.get("Aston Villa"), new int[]{7, 4, 6}[k]); // parfois "gros", parfois non
        standing(League.SERIE_A, s, t.get("Inter"), new int[]{3, 1, 2}[k]);
        standing(League.BUNDESLIGA, s, t.get("Bayern Munich"), new int[]{1, 3, 1}[k]);
        standing(League.BUNDESLIGA, s, t.get("Borussia Dortmund"), new int[]{2, 5, 4}[k]);
        standing(League.LIGUE_1, s, t.get("Paris Saint-Germain"), 1);
    }

    private void standing(long leagueId, int season, Team team, int rank) {
        standings.save(new Standing(leagues.getReferenceById(leagueId), season, team, rank));
    }

    // ------------------------------------------------------------------ Calendriers

    /** 38 journees pour Barcelone et le Real ; les deux Clasicos (J10 et J29) sont communs. */
    private void buildLigaSchedule(int s, Map<Long, List<Fixture>> byTeam) {
        Team barca = t.get("Barcelona"), real = t.get("Real Madrid");
        List<Team> barcaOrder = new ArrayList<>(ligaTeams.subList(2, ligaTeams.size()));
        Collections.shuffle(barcaOrder, rnd);
        barcaOrder.add(9, real);
        List<Team> realOrder = new ArrayList<>(ligaTeams.subList(2, ligaTeams.size()));
        Collections.shuffle(realOrder, rnd);
        realOrder.add(9, barca);

        LocalDate firstMatchday = LocalDate.of(s, 8, 13);
        for (int leg = 0; leg < 2; leg++) {
            for (int i = 0; i < 19; i++) {
                int round = leg * 19 + i + 1;
                LocalDate day = firstMatchday.plusWeeks(round - 1);
                String label = "Regular Season - " + round;
                boolean barcaHome = (i % 2 == 0) ^ (leg == 1);
                addFixture(s, liga, label, day, barca, barcaOrder.get(i), barcaHome, byTeam);
                if (i != 9) {
                    boolean realHome = (i % 2 == 1) ^ (leg == 1);
                    addFixture(s, liga, label, day.plusDays(1), real, realOrder.get(i), realHome, byTeam);
                }
            }
        }
    }

    /**
     * Ligue des champions : phase de groupes (avant 2024) ou phase de ligue (des 2024), puis elimination directe.
     *
     * @param reach dernier tour atteint : 1 = 8e, 2 = quart, 3 = demi, 4 = finale
     */
    private void championsLeague(int s, Team team, int reach, Map<Long, List<Fixture>> byTeam) {
        List<Team> big = shuffled("Bayern Munich", "Liverpool", "Paris Saint-Germain", "Inter", "Arsenal",
                "Borussia Dortmund", "Manchester City");
        List<Team> others = shuffled("Aston Villa", "Benfica", "Club Brugge", "Celtic", "Porto");
        LocalDate start = LocalDate.of(s, 9, 19);
        if (s < 2024) {
            List<Team> group = List.of(big.get(0), others.get(0), others.get(1));
            for (int k = 0; k < 6; k++) {
                addFixture(s, ucl, "Group Stage - " + (k + 1), start.plusWeeks(2L * k), team, group.get(k % 3), k < 3, byTeam);
            }
        } else {
            List<Team> opp = List.of(big.get(0), others.get(0), big.get(4), others.get(1), big.get(5), others.get(2),
                    big.get(6), others.get(3));
            for (int k = 0; k < 8; k++) {
                addFixture(s, ucl, "League Stage - " + (k + 1), start.plusWeeks(2L * k), team, opp.get(k), k % 2 == 0, byTeam);
            }
        }
        int y = s + 1;
        if (reach >= 1) twoLegs(s, ucl, "Round of 16", LocalDate.of(y, 2, 18), LocalDate.of(y, 3, 11), team, others.get(4), byTeam);
        if (reach >= 2) twoLegs(s, ucl, "Quarter-finals", LocalDate.of(y, 4, 8), LocalDate.of(y, 4, 15), team, big.get(1), byTeam);
        if (reach >= 3) twoLegs(s, ucl, "Semi-finals", LocalDate.of(y, 4, 29), LocalDate.of(y, 5, 6), team, big.get(2), byTeam);
        if (reach >= 4) addFixture(s, ucl, "Final", LocalDate.of(y, 5, 31), team, big.get(3), false, byTeam);
    }

    /** Supercoupe d'Espagne (janvier) : deux demi-finales puis une finale Barcelone - Real. */
    private void supercopa(int s, Map<Long, List<Fixture>> byTeam) {
        int y = s + 1;
        addFixture(s, supercopa, "Semi-finals", LocalDate.of(y, 1, 8), t.get("Barcelona"), t.get("Athletic Club"), true, byTeam);
        addFixture(s, supercopa, "Semi-finals", LocalDate.of(y, 1, 9), t.get("Real Madrid"), t.get("Atletico Madrid"), true, byTeam);
        addFixture(s, supercopa, "Final", LocalDate.of(y, 1, 12), t.get("Barcelona"), t.get("Real Madrid"), true, byTeam);
    }

    /** Coupe du Roi : le parcours change selon la saison (Clasico en demi, en finale, ou pas du tout). */
    private void copaDelRey(int s, int idx, Map<Long, List<Fixture>> byTeam) {
        int y = s + 1;
        Team barca = t.get("Barcelona"), real = t.get("Real Madrid");
        addFixture(s, copa, "Round of 32", LocalDate.of(y, 1, 4), barca, t.get("Leganes"), false, byTeam);
        addFixture(s, copa, "Round of 32", LocalDate.of(y, 1, 4), real, t.get("Valladolid"), false, byTeam);
        addFixture(s, copa, "Round of 16", LocalDate.of(y, 1, 16), barca, t.get("Real Betis"), true, byTeam);
        addFixture(s, copa, "Round of 16", LocalDate.of(y, 1, 16), real, t.get("Celta Vigo"), false, byTeam);
        switch (idx % 3) {
            case 0 -> { // Clasico en demi-finale, Barcelone en finale
                addFixture(s, copa, "Quarter-finals", LocalDate.of(y, 2, 1), barca, t.get("Valencia"), true, byTeam);
                addFixture(s, copa, "Quarter-finals", LocalDate.of(y, 2, 1), real, t.get("Getafe"), true, byTeam);
                twoLegs(s, copa, "Semi-finals", LocalDate.of(y, 3, 1), LocalDate.of(y, 4, 2), barca, real, byTeam);
                addFixture(s, copa, "Final", LocalDate.of(y, 4, 26), barca, t.get("Osasuna"), true, byTeam);
            }
            case 1 -> { // les deux sortent en quart
                addFixture(s, copa, "Quarter-finals", LocalDate.of(y, 2, 1), barca, t.get("Athletic Club"), false, byTeam);
                addFixture(s, copa, "Quarter-finals", LocalDate.of(y, 2, 1), real, t.get("Atletico Madrid"), false, byTeam);
            }
            default -> { // demi-finales separees puis finale Clasico
                addFixture(s, copa, "Quarter-finals", LocalDate.of(y, 2, 1), barca, t.get("Valencia"), true, byTeam);
                addFixture(s, copa, "Quarter-finals", LocalDate.of(y, 2, 1), real, t.get("Girona"), true, byTeam);
                twoLegs(s, copa, "Semi-finals", LocalDate.of(y, 2, 25), LocalDate.of(y, 4, 2), barca, t.get("Atletico Madrid"), byTeam);
                twoLegs(s, copa, "Semi-finals", LocalDate.of(y, 2, 26), LocalDate.of(y, 4, 1), real, t.get("Real Sociedad"), byTeam);
                addFixture(s, copa, "Final", LocalDate.of(y, 4, 26), barca, real, true, byTeam);
            }
        }
    }

    /** Ligue des nations (septembre - octobre). */
    private void nationsLeague(int s, Map<Long, List<Fixture>> byTeam) {
        String[][] games = {
                {"Spain", "France", "9", "5"}, {"Turkiye", "Germany", "9", "5"},
                {"Denmark", "Spain", "9", "8"}, {"Turkiye", "Wales", "9", "8"},
                {"England", "Spain", "10", "10"}, {"Netherlands", "Turkiye", "10", "10"},
                {"Spain", "Switzerland", "10", "13"}, {"Iceland", "Turkiye", "10", "13"},
                {"England", "Wales", "10", "13"}, {"Netherlands", "Germany", "10", "13"}};
        for (String[] g : games) {
            addFixture(s, nationsLeague, "League A - " + g[2], LocalDate.of(s, Integer.parseInt(g[2]), Integer.parseInt(g[3])),
                    t.get(g[0]), t.get(g[1]), true, byTeam);
        }
    }

    private void twoLegs(int s, League comp, String round, LocalDate first, LocalDate second, Team team, Team opp,
                         Map<Long, List<Fixture>> byTeam) {
        addFixture(s, comp, round, first, team, opp, false, byTeam);
        addFixture(s, comp, round, second, team, opp, true, byTeam);
    }

    private List<Team> shuffled(String... names) {
        List<Team> list = new ArrayList<>();
        for (String n : names) list.add(t.get(n));
        Collections.shuffle(list, rnd);
        return list;
    }

    private void addFixture(int season, League competition, String round, LocalDate day, Team team, Team opponent,
                            boolean home, Map<Long, List<Fixture>> byTeam) {
        if (!day.isBefore(today)) return; // match pas encore joue
        Team h = home ? team : opponent, a = home ? opponent : team;
        Fixture f = fixtures.save(new Fixture(nextFixtureId--, day.atTime(20, 0).toInstant(ZoneOffset.UTC), season,
                round, competition, h, a, rnd.nextInt(4), rnd.nextInt(3)));
        byTeam.computeIfAbsent(h.getId(), k -> new ArrayList<>()).add(f);
        byTeam.computeIfAbsent(a.getId(), k -> new ArrayList<>()).add(f);
    }

    // ------------------------------------------------------------------ Simulation des statistiques

    private PlayerMatchStat simulateMatch(Player p, Fixture f, Team team, Profile pr) {
        // Clasicos et matchs a elimination directe importants : les joueurs de demo jouent toujours
        boolean clasico = (f.getHomeTeam().getId() == BARCA && f.getAwayTeam().getId() == REAL)
                || (f.getHomeTeam().getId() == REAL && f.getAwayTeam().getId() == BARCA);
        boolean bigStage = Stage.of(f.getRound()) != null;
        if (!clasico && !bigStage && rnd.nextDouble() > pr.playProbability()) return null;
        boolean asAttacker = rnd.nextDouble() < pr.attackerShare();
        // Un meme joueur est plus offensif quand il est aligne en attaque
        double off = asAttacker ? 1.25 : 1.0, def = asAttacker ? 0.6 : 1.0;
        double start = bigStage ? Math.max(pr.startProbability(), 0.8) : pr.startProbability();
        int minutes = rnd.nextDouble() < start ? 60 + rnd.nextInt(31) : 10 + rnd.nextInt(26);
        double k = minutes / 90.0;
        int shots = poisson(pr.shots() * off * k);
        int dribblesAtt = poisson(pr.dribbles() * off * k);
        int duelsWon = poisson(pr.duelsWon() * k);
        // Coherence avec le score : un joueur ne peut pas etre implique dans plus de buts que son equipe n'en marque
        int teamGoals = f.isHome(team) ? f.getHomeGoals() : f.getAwayGoals();
        int goals = Math.min(teamGoals, Math.min(shots, poisson(pr.goals() * off * k)));
        int assists = Math.min(teamGoals - goals, poisson(pr.assists() * k));
        StatBlock block = StatBlock.builder()
                .minutes(minutes)
                .goals(goals)
                .assists(assists)
                .shots(shots)
                .shotsOn(Math.max(goals, binomial(shots, pr.shotsOnRatio())))
                .passes(poisson(pr.passes() / off * k))
                .keyPasses(poisson(pr.keyPasses() * k))
                .dribblesAttempted(dribblesAtt)
                .dribblesSuccess(binomial(dribblesAtt, pr.dribbleRate()))
                .tackles(poisson(pr.tackles() * def * k))
                .interceptions(poisson(pr.interceptions() * def * k))
                .duels((int) Math.round(duelsWon / pr.duelRate()) + rnd.nextInt(2))
                .duelsWon(duelsWon)
                .foulsDrawn(poisson(pr.foulsDrawn() * k))
                .penaltiesWon(poisson(pr.penaltiesWon() * off * k))
                .build();
        double rating = clamp(pr.rating() + rnd.nextGaussian() * 0.45 + 0.5 * goals + 0.3 * assists
                + 0.3 * block.getPenaltiesWon(), 5.5, 10);
        int accuracy = (int) Math.round(clamp(pr.passAccuracy() + rnd.nextGaussian() * 4, 60, 100));
        return new PlayerMatchStat(p, f, team, asAttacker ? Position.ATTACKER : Position.MIDFIELDER,
                Math.round(rating * 10) / 10.0, accuracy, block);
    }

    /**
     * Genere les totaux de l'equipe et la minute de chaque but, en restant coherent avec le score
     * et avec les buts / passes decisives deja attribues aux joueurs de demo.
     */
    private void simulateTeamTotalsAndGoals(Fixture f, List<PlayerMatchStat> stats) {
        // 1. Totaux de chaque equipe concernee (toujours >= la somme de nos joueurs)
        Map<Long, List<PlayerMatchStat>> byTeam = new HashMap<>();
        stats.forEach(s -> byTeam.computeIfAbsent(s.getTeam().getId(), k -> new ArrayList<>()).add(s));
        byTeam.forEach((teamId, list) -> {
            int passes = list.stream().mapToInt(s -> s.getStats().getPasses()).sum();
            int kp = list.stream().mapToInt(s -> s.getStats().getKeyPasses()).sum();
            int shots = list.stream().mapToInt(s -> s.getStats().getShots()).sum();
            teamMatchStats.save(new TeamMatchStat(f, list.get(0).getTeam(),
                    Math.max(passes + 250, 420 + rnd.nextInt(260)),
                    Math.max(kp + 3, 6 + rnd.nextInt(10)),
                    Math.max(shots + 4, 8 + rnd.nextInt(12))));
        });

        // 2. Buts : une minute aleatoire par but, puis attribution aux joueurs de demo
        List<Slot> slots = new ArrayList<>();
        for (int i = 0; i < f.getHomeGoals(); i++) slots.add(randomSlot(f.getHomeTeam()));
        for (int i = 0; i < f.getAwayGoals(); i++) slots.add(randomSlot(f.getAwayTeam()));
        slots.sort((a, b) -> a.minute() != b.minute() ? Integer.compare(a.minute(), b.minute())
                : Integer.compare(a.extra() == null ? 0 : a.extra(), b.extra() == null ? 0 : b.extra()));
        for (PlayerMatchStat s : stats) {
            List<Slot> own = new ArrayList<>(slots.stream().filter(x -> x.team().getId().equals(s.getTeam().getId())).toList());
            Collections.shuffle(own, rnd);
            int goals = s.getStats().getGoals(), assists = s.getStats().getAssists();
            for (Slot x : own) {
                if (goals > 0 && x.scorerAndAssist()[0] == null) {
                    x.scorerAndAssist()[0] = s.getPlayer().getId();
                    goals--;
                } else if (assists > 0 && x.scorerAndAssist()[1] == null && !s.getPlayer().getId().equals(x.scorerAndAssist()[0])) {
                    x.scorerAndAssist()[1] = s.getPlayer().getId();
                    assists--;
                }
            }
        }
        for (Slot x : slots) {
            Long scorer = x.scorerAndAssist()[0], assist = x.scorerAndAssist()[1];
            matchEvents.save(new MatchEvent(f, x.team().getId(), x.minute(), x.extra(), MatchEvent.Kind.GOAL,
                    scorer, scorer == null ? null : nameOf(stats, scorer), assist, assist == null ? null : nameOf(stats, assist)));
        }
    }

    private Slot randomSlot(Team team) {
        int minute = 1 + rnd.nextInt(90);
        Integer extra = minute == 90 ? 1 + rnd.nextInt(5) : null;
        return new Slot(minute, extra, team, new Long[2]);
    }

    private static String nameOf(List<PlayerMatchStat> stats, Long playerId) {
        return stats.stream().filter(s -> s.getPlayer().getId().equals(playerId)).map(s -> s.getPlayer().getName())
                .findFirst().orElse(null);
    }

    private PlayerSeasonStat seasonFromMatches(Player p, Team team, int season, List<PlayerMatchStat> matches) {
        int min = 0, g = 0, a = 0, sh = 0, so = 0, pa = 0, kp = 0, da = 0, ds = 0, ta = 0, in = 0, du = 0, dw = 0,
                fd = 0, pw = 0;
        double ratingSum = 0, accWeighted = 0;
        Map<Position, Integer> minutesByPosition = new EnumMap<>(Position.class);
        for (PlayerMatchStat m : matches) {
            StatBlock s = m.getStats();
            min += s.getMinutes(); g += s.getGoals(); a += s.getAssists(); sh += s.getShots(); so += s.getShotsOn();
            pa += s.getPasses(); kp += s.getKeyPasses(); da += s.getDribblesAttempted(); ds += s.getDribblesSuccess();
            ta += s.getTackles(); in += s.getInterceptions(); du += s.getDuels(); dw += s.getDuelsWon();
            fd += s.getFoulsDrawn(); pw += s.getPenaltiesWon();
            ratingSum += m.getRating();
            accWeighted += m.getPassAccuracy() * (double) s.getPasses();
            minutesByPosition.merge(m.getPosition(), s.getMinutes(), Integer::sum);
        }
        StatBlock block = StatBlock.builder().minutes(min).goals(g).assists(a).shots(sh).shotsOn(so).passes(pa)
                .keyPasses(kp).dribblesAttempted(da).dribblesSuccess(ds).tackles(ta).interceptions(in).duels(du)
                .duelsWon(dw).foulsDrawn(fd).penaltiesWon(pw).build();
        Position main = minutesByPosition.entrySet().stream().max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).orElse(Position.MIDFIELDER);
        Double rating = matches.isEmpty() ? null : Math.round(ratingSum / matches.size() * 100) / 100.0;
        Integer acc = pa == 0 ? null : (int) Math.round(accWeighted / pa);
        return new PlayerSeasonStat(p, liga, team, season, main, matches.size(), rating, acc, block);
    }

    private PlayerSeasonStat randomSeason(Player p, Team team, int season, Position pos) {
        boolean att = pos == Position.ATTACKER;
        int minutes = 600 + rnd.nextInt(2400);
        double k = minutes / 90.0;
        double dribbles = att ? between(0.5, 2.5) : between(0.2, 1.6);
        double duelsWon = att ? between(3, 8) : between(3, 7);
        StatBlock block = StatBlock.builder()
                .minutes(minutes)
                .goals(count(att ? between(0.2, 0.7) : between(0.02, 0.3), k))
                .assists(count(att ? between(0.05, 0.3) : between(0.02, 0.25), k))
                .shots(count(att ? between(1.5, 4) : between(0.4, 2.5), k))
                .shotsOn(count(att ? between(0.5, 1.6) : between(0.15, 0.9), k))
                .passes(count(att ? between(15, 40) : between(30, 75), k))
                .keyPasses(count(between(0.4, 2.2), k))
                .dribblesAttempted(count(dribbles / 0.6, k))
                .dribblesSuccess(count(dribbles, k))
                .tackles(count(att ? between(0.3, 1.2) : between(0.8, 2.8), k))
                .interceptions(count(att ? between(0.1, 0.6) : between(0.3, 1.5), k))
                .duels(count(duelsWon / 0.5, k))
                .duelsWon(count(duelsWon, k))
                .foulsDrawn(count(att ? between(0.8, 2.8) : between(0.4, 2.2), k))
                .penaltiesWon(count(att ? between(0, 0.08) : between(0, 0.04), k))
                .build();
        return new PlayerSeasonStat(p, liga, team, season, pos, (int) Math.ceil(minutes / 80.0),
                Math.round(between(6.4, 7.3) * 100) / 100.0, (int) Math.round(att ? between(65, 85) : between(72, 92)), block);
    }

    private int poisson(double lambda) {
        double l = Math.exp(-lambda), p = 1;
        int k = 0;
        do {
            k++;
            p *= rnd.nextDouble();
        } while (p > l);
        return k - 1;
    }

    private int binomial(int n, double p) {
        int x = 0;
        for (int i = 0; i < n; i++) if (rnd.nextDouble() < p) x++;
        return x;
    }

    private double between(double min, double max) {
        return min + rnd.nextDouble() * (max - min);
    }

    private static int count(double per90, double ninetyS) {
        return (int) Math.round(per90 * ninetyS);
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
}

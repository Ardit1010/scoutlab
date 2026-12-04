package ch.scoutlab.comparison;

import ch.scoutlab.analytics.BigMatchRule;
import ch.scoutlab.analytics.BigMatchService;
import ch.scoutlab.analytics.Metric;
import ch.scoutlab.analytics.Percentiles;
import ch.scoutlab.analytics.StatsCalculator;
import ch.scoutlab.analytics.MomentAnalyzer;
import ch.scoutlab.analytics.Rounds;
import ch.scoutlab.comparison.dto.Dtos.ComparisonDto;
import ch.scoutlab.comparison.dto.Dtos.InfluenceDto;
import ch.scoutlab.comparison.dto.Dtos.MomentDto;
import ch.scoutlab.comparison.dto.Dtos;
import ch.scoutlab.comparison.dto.Dtos.FilterOption;
import ch.scoutlab.comparison.dto.Dtos.MatchFilter;
import ch.scoutlab.comparison.dto.Dtos.PresenceDto;
import ch.scoutlab.comparison.dto.Dtos.TeamRecord;
import ch.scoutlab.repository.FixtureRepository;
import ch.scoutlab.domain.MatchEvent;
import ch.scoutlab.domain.TeamMatchStat;
import ch.scoutlab.repository.MatchEventRepository;
import ch.scoutlab.repository.TeamMatchStatRepository;
import java.util.HashMap;
import ch.scoutlab.comparison.dto.Dtos.MatchDto;
import ch.scoutlab.comparison.dto.Dtos.PercentileDto;
import ch.scoutlab.comparison.dto.Dtos.PlayerComparisonDto;
import ch.scoutlab.comparison.dto.Dtos.PlayerDto;
import ch.scoutlab.comparison.dto.Dtos.PositionShare;
import ch.scoutlab.comparison.dto.Dtos.TeamDto;
import ch.scoutlab.config.ScoutlabProperties;
import ch.scoutlab.domain.League;
import ch.scoutlab.domain.Player;
import ch.scoutlab.domain.PlayerMatchStat;
import ch.scoutlab.domain.PlayerSeasonStat;
import ch.scoutlab.domain.Position;
import ch.scoutlab.domain.Team;
import ch.scoutlab.ingest.DatasetService;
import ch.scoutlab.repository.PlayerMatchStatRepository;
import ch.scoutlab.repository.PlayerRepository;
import ch.scoutlab.repository.PlayerSeasonStatRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class ComparisonService {

    private final PlayerRepository players;
    private final PlayerMatchStatRepository matchStats;
    private final PlayerSeasonStatRepository seasonStats;
    private final BigMatchService bigMatches;
    private final DatasetService dataset;
    private final ScoutlabProperties props;
    private final TeamMatchStatRepository teamMatchStats;
    private final MatchEventRepository matchEvents;
    private final FixtureRepository fixtures;

    public ComparisonService(PlayerRepository players, PlayerMatchStatRepository matchStats,
                             PlayerSeasonStatRepository seasonStats, BigMatchService bigMatches,
                             DatasetService dataset, ScoutlabProperties props,
                             TeamMatchStatRepository teamMatchStats, MatchEventRepository matchEvents,
                             FixtureRepository fixtures) {
        this.fixtures = fixtures;
        this.teamMatchStats = teamMatchStats;
        this.matchEvents = matchEvents;
        this.players = players;
        this.matchStats = matchStats;
        this.seasonStats = seasonStats;
        this.bigMatches = bigMatches;
        this.dataset = dataset;
        this.props = props;
    }

    /**
     * @param position si renseigne, ne garde que les matchs ou chaque joueur a joue a ce poste
     *                 (pour comparer deux joueurs "dans le meme role")
     */
    @Transactional(readOnly = true)
    public ComparisonDto compare(List<Long> playerIds, List<Integer> seasonsParam, Position position) {
        return compare(playerIds, seasonsParam, position, new MatchFilter(null, null, null));
    }

    /**
     * @param filter competition, tour et/ou adversaire choisis pour affiner (ex. Ligue des champions, demi-finales)
     */
    public ComparisonDto compare(List<Long> playerIds, List<Integer> seasonsParam, Position position, MatchFilter filter) {
        return compare(playerIds, seasonsParam, position, filter, java.util.EnumSet.allOf(BigMatchRule.Criterion.class));
    }

    /**
     * @param criteria ce qui compte comme grand match (adversaire du top 5, grosse selection, grand moment)
     */
    @Transactional(readOnly = true)
    public ComparisonDto compare(List<Long> playerIds, List<Integer> seasonsParam, Position position, MatchFilter filter,
                                 java.util.Collection<BigMatchRule.Criterion> criteria) {
        List<Integer> seasons = seasonsParam == null || seasonsParam.isEmpty() ? props.seasonList()
                : seasonsParam.stream().sorted().distinct().toList();
        // Une regle "grand match" par saison (le classement change chaque annee)
        Map<Integer, BigMatchRule> rules = new HashMap<>();
        seasons.forEach(s -> rules.put(s, bigMatches.ruleFor(s, criteria)));

        List<PlayerComparisonDto> result = new ArrayList<>();
        List<Map<Position, int[]>> usages = new ArrayList<>();
        Options options = new Options();
        for (Long id : playerIds) {
            Player player = players.findWithTeam(id)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Joueur inconnu : " + id));
            List<PlayerMatchStat> all = matchStats.findPlayedBySeasons(id, seasons).stream()
                    .filter(m -> !ch.scoutlab.ingest.ImportService.isFriendly(m.getFixture().getCompetition().getName()))
                    .toList();
            all.forEach(m -> options.add(m, rules));                       // choix possibles (avant filtre)
            List<PlayerMatchStat> played = all.stream().filter(m -> matches(filter, m.getFixture(), m.getTeam())).toList();
            Map<Position, int[]> usage = positionUsage(played);
            usages.add(usage);
            int latest = played.stream().mapToInt(m -> m.getFixture().getSeason()).max().orElse(seasons.get(seasons.size() - 1));
            result.add(analyse(player, played, usage, position, latest, rules, seasons, filter));
        }

        // Postes occupes par les deux joueurs : on peut les comparer "au meme poste"
        List<PositionShare> common = new ArrayList<>();
        for (Position p : Position.values()) {
            if (usages.stream().allMatch(u -> u.containsKey(p))) {
                int matches = usages.stream().mapToInt(u -> u.get(p)[0]).min().orElse(0);
                int minutes = usages.stream().mapToInt(u -> u.get(p)[1]).min().orElse(0);
                common.add(new PositionShare(p.name(), p.label(), matches, minutes, 0));
            }
        }
        boolean same = result.stream().map(PlayerComparisonDto::mainPosition).distinct().count() == 1;

        return new ComparisonDto(seasons, dataset.current(), bigMatches.describe(),
                position == null ? null : position.name(), common, same, result, filter, options.build());
    }

    /** Le match correspond-il au filtre (competition, tour, adversaire) vu depuis cette equipe ? */
    static boolean matches(MatchFilter filter, ch.scoutlab.domain.Fixture f, Team team) {
        if (filter == null || filter.isEmpty()) return true;
        if (!filter.competitionIds().isEmpty() && !filter.competitionIds().contains(f.getCompetition().getId())) return false;
        if (filter.stage() != null && !filter.stage().equals(Rounds.group(f.getRound()))) return false;
        return filter.opponentId() == null || filter.opponentId().equals(f.opponentOf(team).getId());
    }

    /** Valeurs possibles des filtres, avec le nombre de matchs des deux joueurs. */
    private static final class Options {
        private final Map<String, Object[]> competitions = new LinkedHashMap<>();
        private final Map<String, Object[]> stages = new LinkedHashMap<>();
        private final Map<String, Object[]> opponents = new LinkedHashMap<>();

        void add(PlayerMatchStat m, Map<Integer, BigMatchRule> rules) {
            var f = m.getFixture();
            BigMatchRule rule = rules.get(f.getSeason());
            boolean isBig = rule != null && !rule.reasons(f, m.getTeam()).isEmpty();
            count(competitions, String.valueOf(f.getCompetition().getId()), f.getCompetition().getName(), isBig);
            String stage = Rounds.group(f.getRound());
            count(stages, stage, stage, isBig);
            Team opp = f.opponentOf(m.getTeam());
            count(opponents, String.valueOf(opp.getId()), opp.getName(), isBig);
        }

        private static void count(Map<String, Object[]> map, String id, String label, boolean big) {
            Object[] v = map.computeIfAbsent(id, k -> new Object[]{label, 0, false});
            v[1] = (int) v[1] + 1;
            v[2] = (boolean) v[2] || big;
        }

        Dtos.FilterOptions build() {
            List<String> stageOrder = List.of("Finale", "Demi-finale", "Quart de finale", "Huitieme de finale",
                    "Seizieme de finale", "Barrage", "Phase de ligue", "Phase de groupes", "Championnat");
            return new Dtos.FilterOptions(
                    list(competitions, Comparator.comparing((FilterOption o) -> -o.matches())),
                    list(stages, Comparator.comparing((FilterOption o) -> stageOrder.indexOf(o.id()) < 0 ? 99 : stageOrder.indexOf(o.id()))),
                    list(opponents, Comparator.comparing(FilterOption::label)));
        }

        private static List<FilterOption> list(Map<String, Object[]> map, Comparator<FilterOption> order) {
            return map.entrySet().stream()
                    .map(e -> new FilterOption(e.getKey(), (String) e.getValue()[0], (int) e.getValue()[1], (boolean) e.getValue()[2]))
                    .sorted(order).toList();
        }
    }

    private PlayerComparisonDto analyse(Player player, List<PlayerMatchStat> played, Map<Position, int[]> usage,
                                        Position filter, int season, Map<Integer, BigMatchRule> rules,
                                        List<Integer> seasons, MatchFilter matchFilter) {
        List<PlayerMatchStat> scope = filter == null ? played
                : played.stream().filter(m -> m.getPosition() == filter).toList();

        // Donnees de match : totaux d'equipe (influence) et buts minute par minute (moments)
        List<Long> fixtureIds = scope.stream().map(m -> m.getFixture().getId()).toList();
        Map<String, TeamMatchStat> teamStats = new HashMap<>();
        Map<Long, List<MatchEvent>> eventsByFixture = new HashMap<>();
        if (!fixtureIds.isEmpty()) {
            teamMatchStats.findByFixtureIds(fixtureIds)
                    .forEach(t -> teamStats.put(t.getFixture().getId() + ":" + t.getTeam().getId(), t));
            matchEvents.findByFixtureIds(fixtureIds)
                    .forEach(e -> eventsByFixture.computeIfAbsent(e.getFixture().getId(), k -> new ArrayList<>()).add(e));
        }
        Map<Long, List<MomentAnalyzer.Moment>> momentsByFixture = new HashMap<>();
        for (PlayerMatchStat m : scope) {
            List<MatchEvent> events = eventsByFixture.get(m.getFixture().getId());
            if (events != null) momentsByFixture.put(m.getFixture().getId(), moments(m, events, player.getId()));
        }

        // Classement de chaque match : grand match (adversaire / selection / moment) et/ou grosse perf perso
        List<PlayerMatchStat> big = new ArrayList<>();
        List<PlayerMatchStat> others = new ArrayList<>();
        List<PlayerMatchStat> perf = new ArrayList<>();
        List<PlayerMatchStat> key = new ArrayList<>(); // grand match OU grosse perf (vue par defaut)
        List<MatchDto> matchList = new ArrayList<>();
        List<MomentDto> moments = new ArrayList<>();
        for (PlayerMatchStat m : scope) {
            Team opponent = m.getFixture().opponentOf(m.getTeam());
            BigMatchRule rule = rules.get(m.getFixture().getSeason());
            List<String> reasons = rule.reasons(m.getFixture(), m.getTeam());
            List<MomentAnalyzer.Moment> ms = momentsByFixture.getOrDefault(m.getFixture().getId(), List.of());
            boolean bigPerf = isBigPerformance(m, ms);
            (reasons.isEmpty() ? others : big).add(m);
            if (bigPerf) perf.add(m);
            if (bigPerf || !reasons.isEmpty()) key.add(m);
            matchList.add(toMatchDto(m, opponent, reasons, rule, bigPerf));
            ms.forEach(x -> moments.add(toMomentDto(m, x, reasons, bigPerf)));
        }
        matchList.sort(Comparator.comparing(MatchDto::kickoff).reversed());
        moments.sort(Comparator.comparing(MomentDto::kickoff).reversed());

        int low = props.lowSampleMinutes();
        List<PositionShare> shares = shares(usage);
        String main = shares.isEmpty() ? (player.getPosition() == null ? null : player.getPosition().name())
                : shares.get(0).code();
        return new PlayerComparisonDto(
                PlayerDto.from(player),
                shares,
                main,
                StatsCalculator.aggregate(scope, low),
                StatsCalculator.aggregate(big, low),
                StatsCalculator.aggregate(others, low),
                StatsCalculator.aggregate(perf, low),
                StatsCalculator.aggregate(key, low),
                Map.of("all", influence(scope, teamStats), "big", influence(big, teamStats),
                        "others", influence(others, teamStats), "perf", influence(perf, teamStats),
                        "key", influence(key, teamStats)),
                presence(played, seasons, rules, matchFilter),
                percentiles(player, season),
                matchList,
                moments);
    }

    /** Note de la grosse perf : 8 ou plus. */
    static final double BIG_PERF_RATING = 8.0;

    /**
     * Grosse performance individuelle, quel que soit l'adversaire :
     * note d'au moins 8, OU au moins 2 buts / passes decisives, OU une action qui a change le resultat.
     */
    static boolean isBigPerformance(PlayerMatchStat m, List<MomentAnalyzer.Moment> moments) {
        boolean rating = m.getRating() != null && m.getRating() >= BIG_PERF_RATING;
        boolean involvement = m.getStats().getGoals() + m.getStats().getAssists() >= 2;
        boolean decisive = moments.stream().anyMatch(MomentAnalyzer.Moment::decisive);
        return rating || involvement || decisive;
    }

    /**
     * Avec lui / sans lui : bilan de son CLUB sur tous ses matchs des saisons choisies,
     * selon que le joueur a joue (au moins une minute) ou non. Separe aussi grands matchs / autres.
     */
    private Map<String, PresenceDto> presence(List<PlayerMatchStat> played, List<Integer> seasons,
                                              Map<Integer, BigMatchRule> rules, MatchFilter filter) {
        java.util.Set<Long> clubIds = played.stream().map(PlayerMatchStat::getTeam)
                .filter(t -> t.getDomesticLeague() != null).map(Team::getId).collect(java.util.stream.Collectors.toSet());
        java.util.Set<Long> playedIds = played.stream().map(m -> m.getFixture().getId())
                .collect(java.util.stream.Collectors.toSet());
        // [portee][0 = avec, 1 = sans][matchs, victoires, nuls, defaites, buts pour, buts contre]
        int[][][] acc = new int[3][2][6];
        if (!clubIds.isEmpty()) {
            for (var f : fixtures.findOfTeams(clubIds, seasons)) {
                if (ch.scoutlab.ingest.ImportService.isFriendly(f.getCompetition().getName())) continue;
                Team team = clubIds.contains(f.getHomeTeam().getId()) ? f.getHomeTeam() : f.getAwayTeam();
                if (!matches(filter, f, team)) continue;
                BigMatchRule rule = rules.get(f.getSeason());
                boolean isBig = rule != null && !rule.reasons(f, team).isEmpty();
                int side = playedIds.contains(f.getId()) ? 0 : 1;
                int own = f.isHome(team) ? f.getHomeGoals() : f.getAwayGoals();
                int other = f.isHome(team) ? f.getAwayGoals() : f.getHomeGoals();
                for (int scopeIdx : new int[]{0, isBig ? 1 : 2}) {
                    int[] r = acc[scopeIdx][side];
                    r[0]++;
                    r[own > other ? 1 : own == other ? 2 : 3]++;
                    r[4] += own;
                    r[5] += other;
                }
            }
        }
        String[] keys = {"all", "big", "others"};
        Map<String, PresenceDto> out = new LinkedHashMap<>();
        for (int i = 0; i < 3; i++) {
            out.put(keys[i], new PresenceDto(record(acc[i][0]), record(acc[i][1])));
        }
        out.put("perf", out.get("all")); // "grosses perfs" est individuel : on montre le bilan global
        out.put("key", out.get("big"));  // grands matchs + grosses perfs : bilan du club dans les grands matchs
        return out;
    }

    private static TeamRecord record(int[] r) {
        return new TeamRecord(r[0], r[1], r[2], r[3], r[4], r[5]);
    }

    /** Rejoue le score du match a partir des buts (sens des buts contre son camp verifie avec le score final). */
    private static List<MomentAnalyzer.Moment> moments(PlayerMatchStat m, List<MatchEvent> events, long playerId) {
        long teamId = m.getTeam().getId();
        var f = m.getFixture();
        int usFinal = f.isHome(m.getTeam()) ? f.getHomeGoals() : f.getAwayGoals();
        int themFinal = f.isHome(m.getTeam()) ? f.getAwayGoals() : f.getHomeGoals();
        List<MomentAnalyzer.Goal> goals = events.stream()
                .map(e -> new MomentAnalyzer.Goal(e.getMinute(), e.getExtraMinute(), e.getTeamId(), e.getScorerId(), e.getAssistId()))
                .toList();
        return MomentAnalyzer.analyse(goals, teamId, playerId, usFinal, themFinal);
    }

    private static MomentDto toMomentDto(PlayerMatchStat m, MomentAnalyzer.Moment x, List<String> reasons, boolean bigPerf) {
        var f = m.getFixture();
        String minute = x.extra() == null || x.extra() == 0 ? x.minute() + "'" : x.minute() + "+" + x.extra() + "'";
        return new MomentDto(f.getId(), f.getKickoff(), f.getCompetition().getName(), f.getRound(),
                f.opponentOf(m.getTeam()).getName(), !reasons.isEmpty(), bigPerf, reasons, minute, x.role(),
                x.usBefore() + "-" + x.themBefore(), x.usAfter() + "-" + x.themAfter(), f.scoreFor(m.getTeam()),
                x.tags().stream().map(MomentAnalyzer.Tag::label).toList(), x.points(), x.decisive());
    }

    /**
     * Part des actions de l'equipe pendant que le joueur est sur le terrain :
     * actions du joueur / (actions de l'equipe x minutes jouees / 90).
     */
    private static InfluenceDto influence(List<PlayerMatchStat> matches, Map<String, TeamMatchStat> teamStats) {
        double passes = 0, teamPasses = 0, kp = 0, teamKp = 0, shots = 0, teamShots = 0, ga = 0, teamGoals = 0;
        int n = 0;
        for (PlayerMatchStat m : matches) {
            TeamMatchStat t = teamStats.get(m.getFixture().getId() + ":" + m.getTeam().getId());
            if (t == null) continue;
            n++;
            double onPitch = m.getStats().getMinutes() / 90.0;
            passes += m.getStats().getPasses();
            teamPasses += t.getPasses() * onPitch;
            kp += m.getStats().getKeyPasses();
            teamKp += t.getKeyPasses() * onPitch;
            shots += m.getStats().getShots();
            teamShots += t.getShots() * onPitch;
            var f = m.getFixture();
            ga += m.getStats().getGoals() + m.getStats().getAssists();
            teamGoals += (f.isHome(m.getTeam()) ? f.getHomeGoals() : f.getAwayGoals()) * onPitch;
        }
        return new InfluenceDto(share(passes, teamPasses), share(kp, teamKp), share(shots, teamShots),
                share(ga, teamGoals), n);
    }

    private static Double share(double part, double total) {
        return total <= 0 ? null : Math.round(Math.min(1.0, part / total) * 1000) / 1000.0;
    }


    /** Pour chaque poste : [nombre de matchs, minutes]. */
    private static Map<Position, int[]> positionUsage(List<PlayerMatchStat> played) {
        Map<Position, int[]> usage = new EnumMap<>(Position.class);
        for (PlayerMatchStat m : played) {
            if (m.getPosition() == null) continue;
            int[] u = usage.computeIfAbsent(m.getPosition(), k -> new int[2]);
            u[0]++;
            u[1] += m.getStats().getMinutes();
        }
        return usage;
    }

    private static List<PositionShare> shares(Map<Position, int[]> usage) {
        int total = usage.values().stream().mapToInt(u -> u[1]).sum();
        return usage.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue()[1], a.getValue()[1]))
                .map(e -> new PositionShare(e.getKey().name(), e.getKey().label(), e.getValue()[0], e.getValue()[1],
                        total == 0 ? 0 : Math.round(100f * e.getValue()[1] / total)))
                .toList();
    }

    private MatchDto toMatchDto(PlayerMatchStat m, Team opponent, List<String> reasons, BigMatchRule rule, boolean bigPerf) {
        var s = m.getStats();
        var f = m.getFixture();
        String rank = rule.rankOf(opponent).map(r -> r.rank() + "e " + r.leagueName()).orElse(null);
        return new MatchDto(f.getId(), f.getSeason(), f.getKickoff(), f.getCompetition().getName(), f.getRound(),
                Rounds.label(f.getRound()),
                TeamDto.from(opponent), rank, f.isHome(m.getTeam()), f.scoreFor(m.getTeam()), f.resultFor(m.getTeam()),
                !reasons.isEmpty(), bigPerf, reasons, m.getPosition() == null ? null : m.getPosition().label(),
                s.getMinutes(), s.getGoals(), s.getAssists(), s.getPenaltiesWon(), s.getKeyPasses(), s.getShots(),
                s.getDribblesSuccess(), s.getFoulsDrawn(), m.getRating());
    }

    /**
     * Percentiles du joueur face aux joueurs de SON poste dans son championnat (stats de saison) :
     * un milieu est compare a des milieux, un attaquant a des attaquants.
     */
    private PercentileDto percentiles(Player player, int season) {
        Team team = player.getTeam();
        if (team == null || team.getDomesticLeague() == null) return null;
        League league = team.getDomesticLeague();

        PlayerSeasonStat own = seasonStats.findByPlayerIdAndLeagueIdAndSeason(player.getId(), league.getId(), season)
                .stream().max(Comparator.comparingInt(s -> s.getStats().getMinutes())).orElse(null);
        if (own == null) return null;
        Position position = Objects.requireNonNullElse(own.getPosition(), player.getPosition());
        if (position == null) return null;

        List<PlayerSeasonStat> pool = seasonStats.findPool(league.getId(), season, position, props.percentileMinMinutes());
        if (pool.isEmpty()) return null;

        Map<String, Integer> values = new LinkedHashMap<>();
        for (Metric metric : Metric.values()) {
            List<Double> population = pool.stream().map(s -> metric.per90(s.getStats())).toList();
            values.put(metric.key(), Percentiles.of(metric.per90(own.getStats()), population));
        }
        if (own.getPassAccuracy() != null) {
            List<Double> population = pool.stream().filter(s -> s.getPassAccuracy() != null)
                    .map(s -> s.getPassAccuracy().doubleValue()).toList();
            values.put("passAccuracy", Percentiles.of(own.getPassAccuracy(), population));
        }
        return new PercentileDto(league.getName(), position.label(), pool.size(), values);
    }
}

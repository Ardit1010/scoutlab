package ch.scoutlab.ingest;

import ch.scoutlab.domain.AppSetting;
import ch.scoutlab.domain.League;
import ch.scoutlab.repository.AppSettingRepository;
import ch.scoutlab.repository.FixtureRepository;
import ch.scoutlab.repository.LeagueRepository;
import ch.scoutlab.repository.PlayerMatchStatRepository;
import ch.scoutlab.repository.PlayerRepository;
import ch.scoutlab.repository.PlayerSeasonStatRepository;
import ch.scoutlab.repository.StandingRepository;
import ch.scoutlab.repository.TeamRepository;
import ch.scoutlab.repository.MatchEventRepository;
import ch.scoutlab.repository.TeamMatchStatRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Sait d'ou viennent les donnees (DEMO fictive ou API reelle) et sait vider la base.
 */
@Service
public class DatasetService {

    public static final String DEMO = "DEMO", API = "API", EMPTY = "EMPTY";

    private final AppSettingRepository settings;
    private final LeagueRepository leagues;
    private final TeamRepository teams;
    private final StandingRepository standings;
    private final PlayerRepository players;
    private final FixtureRepository fixtures;
    private final PlayerMatchStatRepository matchStats;
    private final PlayerSeasonStatRepository seasonStats;
    private final MatchEventRepository matchEvents;
    private final TeamMatchStatRepository teamMatchStats;
    private final ch.scoutlab.repository.ExternalRefRepository externalRefs;

    public DatasetService(AppSettingRepository settings, LeagueRepository leagues, TeamRepository teams,
                          StandingRepository standings, PlayerRepository players, FixtureRepository fixtures,
                          PlayerMatchStatRepository matchStats, PlayerSeasonStatRepository seasonStats,
                          MatchEventRepository matchEvents, TeamMatchStatRepository teamMatchStats,
                          ch.scoutlab.repository.ExternalRefRepository externalRefs) {
        this.externalRefs = externalRefs;
        this.matchEvents = matchEvents;
        this.teamMatchStats = teamMatchStats;
        this.settings = settings;
        this.leagues = leagues;
        this.teams = teams;
        this.standings = standings;
        this.players = players;
        this.fixtures = fixtures;
        this.matchStats = matchStats;
        this.seasonStats = seasonStats;
    }

    @Transactional(readOnly = true)
    public String current() {
        return settings.findById(AppSetting.DATASET).map(AppSetting::getValue).orElse(EMPTY);
    }

    @Transactional
    public void set(String value) {
        AppSetting s = settings.findById(AppSetting.DATASET).orElseGet(() -> new AppSetting(AppSetting.DATASET, value));
        s.setValue(value);
        settings.save(s);
    }

    /** Vide toutes les donnees (ordre inverse des cles etrangeres) puis recree les competitions de base. */
    @Transactional
    public void resetAll() {
        externalRefs.deleteAllInBatch();
        matchEvents.deleteAllInBatch();
        teamMatchStats.deleteAllInBatch();
        matchStats.deleteAllInBatch();
        seasonStats.deleteAllInBatch();
        fixtures.deleteAllInBatch();
        standings.deleteAllInBatch();
        players.deleteAllInBatch();
        teams.deleteAllInBatch();
        leagues.deleteAllInBatch();
        ensureCoreLeagues();
        set(EMPTY);
    }

    /** Si la base contient la demo, on la vide avant d'importer des donnees reelles. */
    @Transactional
    public void switchToRealData() {
        if (DEMO.equals(current())) {
            resetAll();
        }
        ensureCoreLeagues();
        set(API);
    }

    @Transactional
    public void ensureCoreLeagues() {
        List<League> core = List.of(
                new League(League.LA_LIGA, "La Liga", "Spain", true),
                new League(League.PREMIER_LEAGUE, "Premier League", "England", true),
                new League(League.SERIE_A, "Serie A", "Italy", true),
                new League(League.BUNDESLIGA, "Bundesliga", "Germany", true),
                new League(League.LIGUE_1, "Ligue 1", "France", true),
                new League(League.CHAMPIONS_LEAGUE, "UEFA Champions League", "World", false));
        for (League l : core) {
            if (!leagues.existsById(l.getId())) leagues.save(l);
        }
    }
}

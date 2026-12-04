package ch.scoutlab.ingest.api;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Structure (partielle) des reponses JSON d'API-Football v3.
 * Seuls les champs utilises sont declares ; les autres sont ignores.
 */
public final class ApiFootballModels {

    private ApiFootballModels() {
    }

    public record ApiResponse<T>(Object errors, Integer results, Paging paging, List<T> response) {
    }

    public record Paging(Integer current, Integer total) {
    }

    // ---- Referentiels
    public record TeamRef(Long id, String name, String logo) {
    }

    public record LeagueRef(Long id, String name, String country, Integer season, String round) {
    }

    // ---- /players et /fixtures/players
    public record PlayerEntry(PlayerInfo player, List<StatEntry> statistics) {
    }

    public record PlayerInfo(Long id, String name, String firstname, String lastname, Birth birth,
                             String nationality, String photo) {
    }

    public record Birth(String date) {
    }

    public record StatEntry(TeamRef team, LeagueRef league, Games games, Shots shots, Goals goals, Passes passes,
                            Tackles tackles, Duels duels, Dribbles dribbles, Fouls fouls, Penalty penalty) {
    }

    public record Fouls(Integer drawn, Integer committed) {
    }

    /** "won" = penaltys obtenus (provoques) par le joueur. */
    public record Penalty(Integer won, Integer scored, Integer missed) {
    }

    /** Attention : "appearences" est bien orthographie ainsi dans l'API. */
    public record Games(Integer appearences, Integer minutes, String position, String rating, Boolean substitute) {
    }

    public record Shots(Integer total, Integer on) {
    }

    public record Goals(Integer total, Integer assists) {
    }

    /** "accuracy" est un nombre dans /players et une chaine ("85" ou "85%") dans /fixtures/players. */
    public record Passes(Integer total, Integer key, String accuracy) {
    }

    public record Tackles(Integer total, Integer interceptions) {
    }

    public record Duels(Integer total, Integer won) {
    }

    public record Dribbles(Integer attempts, Integer success) {
    }

    // ---- /fixtures
    public record FixtureEntry(FixtureInfo fixture, LeagueRef league, Teams teams, Score goals) {
    }

    public record FixtureInfo(Long id, String date, Status status) {
    }

    public record Status(@JsonProperty("short") String code) {
    }

    public record Teams(TeamRef home, TeamRef away) {
    }

    public record Score(Integer home, Integer away) {
    }

    // ---- /fixtures/players
    public record FixtureTeamPlayers(TeamRef team, List<PlayerEntry> players) {
    }

    // ---- /fixtures/events (buts, cartons, changements...)
    public record EventEntry(EventTime time, TeamRef team, Ref player, Ref assist, String type, String detail) {
    }

    public record EventTime(Integer elapsed, Integer extra) {
    }

    public record Ref(Long id, String name) {
    }

    // ---- /trophies
    public record TrophyEntry(String league, String country, String season, String place) {
    }

    // ---- /standings
    public record StandingsEntry(LeagueStandings league) {
    }

    public record LeagueStandings(Long id, String name, Integer season, List<List<StandingRow>> standings) {
    }

    public record StandingRow(Integer rank, TeamRef team) {
    }
}

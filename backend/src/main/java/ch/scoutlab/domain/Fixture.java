package ch.scoutlab.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;

/**
 * Match joue. L'id est celui d'API-Football.
 */
@Entity
@Table(name = "fixture")
public class Fixture {

    @Id
    private Long id;
    private Instant kickoff;
    private int season;
    private String round;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private League competition;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Team homeTeam;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Team awayTeam;

    private Integer homeGoals;
    private Integer awayGoals;

    protected Fixture() {
    }

    public Fixture(Long id, Instant kickoff, int season, String round, League competition,
                   Team homeTeam, Team awayTeam, Integer homeGoals, Integer awayGoals) {
        this.id = id;
        this.kickoff = kickoff;
        this.season = season;
        this.round = round;
        this.competition = competition;
        this.homeTeam = homeTeam;
        this.awayTeam = awayTeam;
        this.homeGoals = homeGoals;
        this.awayGoals = awayGoals;
    }

    public boolean isHome(Team team) {
        return Objects.equals(homeTeam.getId(), team.getId());
    }

    public Team opponentOf(Team team) {
        return isHome(team) ? awayTeam : homeTeam;
    }

    /** Score vu depuis l'equipe donnee, ex. "2-1". */
    public String scoreFor(Team team) {
        if (homeGoals == null || awayGoals == null) return "-";
        return isHome(team) ? homeGoals + "-" + awayGoals : awayGoals + "-" + homeGoals;
    }

    /** Resultat vu depuis l'equipe donnee : V (victoire), N (nul), D (defaite). */
    public String resultFor(Team team) {
        if (homeGoals == null || awayGoals == null) return null;
        int own = isHome(team) ? homeGoals : awayGoals;
        int other = isHome(team) ? awayGoals : homeGoals;
        return own > other ? "V" : own == other ? "N" : "D";
    }

    public void setRound(String round) { this.round = round; }

    public Long getId() { return id; }
    public Instant getKickoff() { return kickoff; }
    public int getSeason() { return season; }
    public String getRound() { return round; }
    public League getCompetition() { return competition; }
    public Team getHomeTeam() { return homeTeam; }
    public Team getAwayTeam() { return awayTeam; }
    public Integer getHomeGoals() { return homeGoals; }
    public Integer getAwayGoals() { return awayGoals; }
}

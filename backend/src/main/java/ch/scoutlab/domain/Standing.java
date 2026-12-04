package ch.scoutlab.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Classement d'une equipe dans un championnat pour une saison.
 */
@Entity
@Table(name = "standing", uniqueConstraints = @UniqueConstraint(columnNames = {"league_id", "season", "team_id"}))
public class Standing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private League league;

    private int season;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Team team;

    @Column(name = "table_rank")
    private int rank;

    protected Standing() {
    }

    public Standing(League league, int season, Team team, int rank) {
        this.league = league;
        this.season = season;
        this.team = team;
        this.rank = rank;
    }

    public Long getId() { return id; }
    public League getLeague() { return league; }
    public int getSeason() { return season; }
    public Team getTeam() { return team; }
    public int getRank() { return rank; }

    public void setRank(int rank) { this.rank = rank; }
}

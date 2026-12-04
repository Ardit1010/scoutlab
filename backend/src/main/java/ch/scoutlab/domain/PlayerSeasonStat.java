package ch.scoutlab.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Totaux d'un joueur sur une saison dans un championnat.
 * Sert de population de reference pour calculer les percentiles.
 */
@Entity
@Table(name = "player_season_stat",
        uniqueConstraints = @UniqueConstraint(columnNames = {"player_id", "league_id", "season", "team_id"}))
public class PlayerSeasonStat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private League league;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Team team;

    private int season;

    @Enumerated(EnumType.STRING)
    @Column(name = "player_position")
    private Position position;

    private int appearances;
    private Double rating;
    private Integer passAccuracy;

    @Embedded
    private StatBlock stats;

    protected PlayerSeasonStat() {
    }

    public PlayerSeasonStat(Player player, League league, Team team, int season, Position position,
                            int appearances, Double rating, Integer passAccuracy, StatBlock stats) {
        this.player = player;
        this.league = league;
        this.team = team;
        this.season = season;
        this.position = position;
        this.appearances = appearances;
        this.rating = rating;
        this.passAccuracy = passAccuracy;
        this.stats = stats;
    }

    public void update(Position position, int appearances, Double rating, Integer passAccuracy, StatBlock stats) {
        this.position = position;
        this.appearances = appearances;
        this.rating = rating;
        this.passAccuracy = passAccuracy;
        this.stats = stats;
    }

    public Long getId() { return id; }
    public Player getPlayer() { return player; }
    public League getLeague() { return league; }
    public Team getTeam() { return team; }
    public int getSeason() { return season; }
    public Position getPosition() { return position; }
    public int getAppearances() { return appearances; }
    public Double getRating() { return rating; }
    public Integer getPassAccuracy() { return passAccuracy; }
    public StatBlock getStats() { return stats; }
}

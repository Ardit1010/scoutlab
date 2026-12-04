package ch.scoutlab.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Performance d'un joueur lors d'un match (table de faits).
 */
@Entity
@Table(name = "player_match_stat", uniqueConstraints = @UniqueConstraint(columnNames = {"player_id", "fixture_id"}))
public class PlayerMatchStat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Fixture fixture;

    /** Equipe pour laquelle le joueur a joue ce match. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Team team;

    /** Poste occupe pendant CE match (un joueur peut etre milieu un jour, attaquant le suivant). */
    @Enumerated(EnumType.STRING)
    @Column(name = "match_position")
    private Position position;

    /** Note du match (0-10), peut etre absente. */
    private Double rating;
    /** Precision des passes en %, peut etre absente. */
    private Integer passAccuracy;

    @Embedded
    private StatBlock stats;

    protected PlayerMatchStat() {
    }

    public PlayerMatchStat(Player player, Fixture fixture, Team team, Position position, Double rating,
                           Integer passAccuracy, StatBlock stats) {
        this.player = player;
        this.fixture = fixture;
        this.team = team;
        this.position = position;
        this.rating = rating;
        this.passAccuracy = passAccuracy;
        this.stats = stats;
    }

    public Position getPosition() { return position; }

    public Long getId() { return id; }
    public Player getPlayer() { return player; }
    public Fixture getFixture() { return fixture; }
    public Team getTeam() { return team; }
    public Double getRating() { return rating; }
    public Integer getPassAccuracy() { return passAccuracy; }
    public StatBlock getStats() { return stats; }
}

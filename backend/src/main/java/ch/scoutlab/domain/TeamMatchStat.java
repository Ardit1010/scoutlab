package ch.scoutlab.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Totaux d'une equipe sur un match. Sert a mesurer l'INFLUENCE d'un joueur :
 * quelle part du jeu de son equipe passe par lui.
 */
@Entity
@Table(name = "team_match_stat", uniqueConstraints = @UniqueConstraint(columnNames = {"fixture_id", "team_id"}))
public class TeamMatchStat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Fixture fixture;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Team team;

    private int passes;
    private int keyPasses;
    private int shots;

    protected TeamMatchStat() {
    }

    public TeamMatchStat(Fixture fixture, Team team, int passes, int keyPasses, int shots) {
        this.fixture = fixture;
        this.team = team;
        this.passes = passes;
        this.keyPasses = keyPasses;
        this.shots = shots;
    }

    public Long getId() { return id; }
    public Fixture getFixture() { return fixture; }
    public Team getTeam() { return team; }
    public int getPasses() { return passes; }
    public int getKeyPasses() { return keyPasses; }
    public int getShots() { return shots; }
}

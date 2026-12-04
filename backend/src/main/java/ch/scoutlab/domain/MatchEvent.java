package ch.scoutlab.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * But marque pendant un match, avec sa minute. Permet de reconstituer l'evolution du score
 * et donc de savoir si un but a CHANGE le match (egalisation, but de la victoire...).
 * Les joueurs sont references par id (sans cle etrangere) car tous ne sont pas en base.
 */
@Entity
@Table(name = "match_event")
public class MatchEvent {

    public enum Kind { GOAL, PENALTY_GOAL, OWN_GOAL }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Fixture fixture;

    /** Equipe qui marque (pour un but contre son camp : l'equipe qui en BENEFICIE). */
    private Long teamId;

    @Column(name = "goal_minute") // "minute" est un mot reserve en SQL
    private int minute;
    private Integer extraMinute;

    @Enumerated(EnumType.STRING)
    private Kind kind;

    private Long scorerId;
    private String scorerName;
    private Long assistId;
    private String assistName;

    protected MatchEvent() {
    }

    public MatchEvent(Fixture fixture, Long teamId, int minute, Integer extraMinute, Kind kind,
                      Long scorerId, String scorerName, Long assistId, String assistName) {
        this.fixture = fixture;
        this.teamId = teamId;
        this.minute = minute;
        this.extraMinute = extraMinute;
        this.kind = kind;
        this.scorerId = scorerId;
        this.scorerName = scorerName;
        this.assistId = assistId;
        this.assistName = assistName;
    }

    /** Minute lisible : 90+3' */
    public String minuteLabel() {
        return extraMinute == null || extraMinute == 0 ? minute + "'" : minute + "+" + extraMinute + "'";
    }

    public Long getId() { return id; }
    public Fixture getFixture() { return fixture; }
    public Long getTeamId() { return teamId; }
    public int getMinute() { return minute; }
    public Integer getExtraMinute() { return extraMinute; }
    public Kind getKind() { return kind; }
    public Long getScorerId() { return scorerId; }
    public String getScorerName() { return scorerName; }
    public Long getAssistId() { return assistId; }
    public String getAssistName() { return assistName; }
}

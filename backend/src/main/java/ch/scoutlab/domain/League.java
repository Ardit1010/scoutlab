package ch.scoutlab.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Competition (championnat national ou coupe d'Europe). L'id est celui d'API-Football.
 */
@Entity
@Table(name = "league")
public class League {

    /** IDs API-Football des competitions utilisees. */
    public static final long LA_LIGA = 140, PREMIER_LEAGUE = 39, SERIE_A = 135, BUNDESLIGA = 78, LIGUE_1 = 61,
            CHAMPIONS_LEAGUE = 2;

    @Id
    private Long id;
    private String name;
    private String country;
    /** Fait partie des 5 grands championnats europeens. */
    private boolean big5;

    protected League() {
    }

    public League(Long id, String name, String country, boolean big5) {
        this.id = id;
        this.name = name;
        this.country = country;
        this.big5 = big5;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCountry() { return country; }
    public boolean isBig5() { return big5; }
}

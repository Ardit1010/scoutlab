package ch.scoutlab.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "team")
public class Team {

    @Id
    private Long id;
    private String name;
    private String logo;

    /** Championnat national de l'equipe (sert a savoir si c'est une "grosse equipe"). */
    @ManyToOne(fetch = FetchType.LAZY)
    private League domesticLeague;

    /** Equipe importee en entier : ses nouveaux matchs sont importes chaque nuit. */
    @jakarta.persistence.Column(columnDefinition = "boolean default false not null")
    private boolean followed;

    protected Team() {
    }

    public boolean isFollowed() { return followed; }
    public void setFollowed(boolean followed) { this.followed = followed; }

    public Team(Long id, String name, String logo) {
        this.id = id;
        this.name = name;
        this.logo = logo;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getLogo() { return logo; }
    public League getDomesticLeague() { return domesticLeague; }

    public void setName(String name) { this.name = name; }
    public void setLogo(String logo) { this.logo = logo; }
    public void setDomesticLeague(League domesticLeague) { this.domesticLeague = domesticLeague; }
}

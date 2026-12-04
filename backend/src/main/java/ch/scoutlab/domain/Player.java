package ch.scoutlab.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.Period;

@Entity
@Table(name = "player")
public class Player {

    @Id
    private Long id;
    private String name;
    private String fullName;
    private LocalDate birthDate;
    private String nationality;
    private String photo;

    @Enumerated(EnumType.STRING)
    @Column(name = "player_position")
    private Position position;

    @ManyToOne(fetch = FetchType.LAZY)
    private Team team;

    /** Selection nationale du joueur (ses matchs internationaux comptent aussi). */
    @ManyToOne(fetch = FetchType.LAZY)
    private Team nationalTeam;

    /** Joueur suivi : ses nouveaux matchs sont importes automatiquement chaque nuit. */
    private boolean followed;

    /** Nom + nom complet sans accents ni majuscules : "Güler" se trouve en tapant "guler". */
    private String searchName;

    @jakarta.persistence.PrePersist
    @jakarta.persistence.PreUpdate
    public void indexForSearch() {
        String s = (name == null ? "" : name) + " " + (fullName == null ? "" : fullName);
        searchName = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT).trim();
    }

    public String getSearchName() { return searchName; }

    protected Player() {
    }

    public Player(Long id, String name) {
        this.id = id;
        this.name = name;
    }

    public Integer getAge() {
        return birthDate == null ? null : Period.between(birthDate, LocalDate.now()).getYears();
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getFullName() { return fullName; }
    public LocalDate getBirthDate() { return birthDate; }
    public String getNationality() { return nationality; }
    public String getPhoto() { return photo; }
    public Position getPosition() { return position; }
    public Team getTeam() { return team; }

    public void setName(String name) { this.name = name; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }
    public void setNationality(String nationality) { this.nationality = nationality; }
    public void setPhoto(String photo) { this.photo = photo; }
    public void setPosition(Position position) { this.position = position; }
    public void setTeam(Team team) { this.team = team; }
    public Team getNationalTeam() { return nationalTeam; }
    public void setNationalTeam(Team nationalTeam) { this.nationalTeam = nationalTeam; }
    public boolean isFollowed() { return followed; }
    public void setFollowed(boolean followed) { this.followed = followed; }
}

package ch.scoutlab.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Correspondance entre l'identifiant d'une source externe (ex. PitchAPI "p_2gRmEE")
 * et l'identifiant interne (ex. le joueur 133609 deja connu via API-Football).
 * C'est ce qui permet de suivre le MEME joueur sur des saisons venant de deux API differentes.
 */
@Entity
@Table(name = "external_ref", uniqueConstraints = @UniqueConstraint(columnNames = {"source", "kind", "external_id"}))
public class ExternalRef {

    public enum Kind { PLAYER, TEAM, FIXTURE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String source;

    @Column(name = "kind")
    private String kind;

    @Column(name = "external_id")
    private String externalId;

    private Long localId;

    protected ExternalRef() {
    }

    public ExternalRef(String source, Kind kind, String externalId, Long localId) {
        this.source = source;
        this.kind = kind.name();
        this.externalId = externalId;
        this.localId = localId;
    }

    public String getSource() { return source; }
    public String getKind() { return kind; }
    public String getExternalId() { return externalId; }
    public Long getLocalId() { return localId; }
}

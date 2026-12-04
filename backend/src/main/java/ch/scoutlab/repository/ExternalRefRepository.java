package ch.scoutlab.repository;

import ch.scoutlab.domain.ExternalRef;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface ExternalRefRepository extends JpaRepository<ExternalRef, Long> {

    Optional<ExternalRef> findBySourceAndKindAndExternalId(String source, String kind, String externalId);

    Optional<ExternalRef> findFirstBySourceAndKindAndLocalId(String source, String kind, Long localId);

    java.util.List<ExternalRef> findBySourceAndKind(String source, String kind);

    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from ExternalRef r where r.source = :source and r.kind = :kind")
    void deleteBySourceAndKind(String source, String kind);

    /** Plus grand identifiant interne deja attribue pour ce type (pour en generer un nouveau). */
    @Query("select max(r.localId) from ExternalRef r where r.kind = :kind")
    Long maxLocalId(String kind);
}

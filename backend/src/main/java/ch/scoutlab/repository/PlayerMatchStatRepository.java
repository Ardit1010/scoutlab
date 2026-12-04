package ch.scoutlab.repository;

import ch.scoutlab.domain.PlayerMatchStat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface PlayerMatchStatRepository extends JpaRepository<PlayerMatchStat, Long> {

    boolean existsByFixtureId(Long fixtureId);

    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from PlayerMatchStat m where m.fixture.id in :ids")
    void deleteByFixtureIds(java.util.Collection<Long> ids);

    /** Tous les matchs d'un joueur sur une saison, avec adversaires et competition (une seule requete SQL). */
    @Query("""
            select m from PlayerMatchStat m
              join fetch m.fixture f
              join fetch f.competition
              join fetch f.homeTeam ht left join fetch ht.domesticLeague
              join fetch f.awayTeam awt left join fetch awt.domesticLeague
              join fetch m.team
            where m.player.id = :playerId and f.season in :seasons and m.stats.minutes > 0
            order by f.kickoff
            """)
    List<PlayerMatchStat> findPlayedBySeasons(Long playerId, java.util.Collection<Integer> seasons);
}

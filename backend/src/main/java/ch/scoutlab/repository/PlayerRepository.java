package ch.scoutlab.repository;

import ch.scoutlab.domain.Player;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface PlayerRepository extends JpaRepository<Player, Long> {

    /** Joueurs dont le nom correspond ET qui ont des stats de match (donc comparables). */
    @Query("""
            select p from Player p left join fetch p.team
            where (p.searchName like concat('%', :q, '%')
                   or lower(p.name) like lower(concat('%', :q, '%')))
              and exists (select 1 from PlayerMatchStat m where m.player = p)
            order by p.name
            """)
    List<Player> searchComparable(String q, Pageable page);

    List<Player> findByFollowedTrue();

    List<Player> findBySearchNameIsNull();

    List<Player> findBySearchNameContaining(String fragment);

    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from Player p where p.id >= :minId and not exists (select 1 from PlayerMatchStat m where m.player = p)"
            + " and not exists (select 1 from PlayerSeasonStat s where s.player = p)")
    int deleteOrphansFrom(long minId);

    @Query("select p from Player p left join p.team t left join p.nationalTeam n where t.id = :teamId or n.id = :teamId")
    List<Player> findByAnyTeam(Long teamId);

    @Query("""
            select p from Player p left join fetch p.team t left join fetch t.domesticLeague
            left join fetch p.nationalTeam where p.id = :id
            """)
    java.util.Optional<Player> findWithTeam(Long id);
}

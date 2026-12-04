package ch.scoutlab.repository;

import ch.scoutlab.domain.Standing;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface StandingRepository extends JpaRepository<Standing, Long> {

    Optional<Standing> findByLeagueIdAndSeasonAndTeamId(Long leagueId, int season, Long teamId);

    boolean existsBySeason(int season);

    @Query("select s from Standing s join fetch s.team where s.league.id = :leagueId and s.season = :season order by s.rank")
    List<Standing> findTable(Long leagueId, int season);

    @Query("select s from Standing s join fetch s.team join fetch s.league where s.season = :season")
    List<Standing> findAllBySeason(int season);
}

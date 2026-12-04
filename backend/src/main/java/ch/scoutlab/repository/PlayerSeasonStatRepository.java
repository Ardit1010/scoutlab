package ch.scoutlab.repository;

import ch.scoutlab.domain.PlayerSeasonStat;
import ch.scoutlab.domain.Position;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface PlayerSeasonStatRepository extends JpaRepository<PlayerSeasonStat, Long> {

    /** Population de reference pour les percentiles : meme championnat, meme poste, assez de minutes. */
    @Query("""
            select s from PlayerSeasonStat s
            where s.league.id = :leagueId and s.season = :season and s.position = :position
              and s.stats.minutes >= :minMinutes
            """)
    List<PlayerSeasonStat> findPool(Long leagueId, int season, Position position, int minMinutes);

    List<PlayerSeasonStat> findByPlayerIdAndLeagueIdAndSeason(Long playerId, Long leagueId, int season);

    Optional<PlayerSeasonStat> findByPlayerIdAndLeagueIdAndSeasonAndTeamId(Long playerId, Long leagueId, int season, Long teamId);
}

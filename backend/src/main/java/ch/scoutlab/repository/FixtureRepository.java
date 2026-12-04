package ch.scoutlab.repository;

import ch.scoutlab.domain.Fixture;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface FixtureRepository extends JpaRepository<Fixture, Long> {

    /** Saisons pour lesquelles on a des matchs en base. */
    @Query("select distinct f.season from Fixture f order by f.season")
    List<Integer> findSeasons();

    /** Tous les matchs de ces equipes sur ces saisons (avec ou sans le joueur). */
    @Query("""
            select f from Fixture f join fetch f.competition join fetch f.homeTeam join fetch f.awayTeam
            where (f.homeTeam.id in :teamIds or f.awayTeam.id in :teamIds) and f.season in :seasons
              and f.homeGoals is not null
            """)
    List<Fixture> findOfTeams(java.util.Collection<Long> teamIds, java.util.Collection<Integer> seasons);
}

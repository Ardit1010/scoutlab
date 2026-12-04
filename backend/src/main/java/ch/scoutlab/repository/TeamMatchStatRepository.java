package ch.scoutlab.repository;

import ch.scoutlab.domain.TeamMatchStat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface TeamMatchStatRepository extends JpaRepository<TeamMatchStat, Long> {

    boolean existsByFixtureIdAndTeamId(Long fixtureId, Long teamId);

    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from TeamMatchStat t where t.fixture.id in :ids")
    void deleteByFixtureIds(Collection<Long> ids);

    @Query("select t from TeamMatchStat t join fetch t.team where t.fixture.id in :fixtureIds")
    List<TeamMatchStat> findByFixtureIds(Collection<Long> fixtureIds);
}

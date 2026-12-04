package ch.scoutlab.repository;

import ch.scoutlab.domain.MatchEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface MatchEventRepository extends JpaRepository<MatchEvent, Long> {

    boolean existsByFixtureId(Long fixtureId);

    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from MatchEvent e where e.fixture.id in :ids")
    void deleteByFixtureIds(Collection<Long> ids);

    @Query("select e from MatchEvent e where e.fixture.id in :fixtureIds order by e.minute, e.extraMinute")
    List<MatchEvent> findByFixtureIds(Collection<Long> fixtureIds);
}

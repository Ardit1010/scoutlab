package ch.scoutlab.comparison;

import ch.scoutlab.comparison.dto.Dtos.MatchFilter;
import ch.scoutlab.domain.Fixture;
import ch.scoutlab.domain.League;
import ch.scoutlab.domain.Team;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MatchFilterTest {

    private final League ucl = new League(2L, "UEFA Champions League", "World", false);
    private final Team barca = new Team(529L, "Barcelona", null);
    private final Team inter = new Team(505L, "Inter", null);
    private final Fixture semi = new Fixture(1L, Instant.now(), 2024, "Semi-finals", ucl, barca, inter, 3, 3);

    @Test
    void emptyFilterKeepsEverything() {
        assertThat(ComparisonService.matches(new MatchFilter(null, null, null), semi, barca)).isTrue();
    }

    @Test
    void filtersByOneOrSeveralCompetitions() {
        assertThat(ComparisonService.matches(new MatchFilter(List.of(2L), null, null), semi, barca)).isTrue();
        assertThat(ComparisonService.matches(new MatchFilter(List.of(140L), null, null), semi, barca)).isFalse();
        // Liga + Ligue des champions
        assertThat(ComparisonService.matches(new MatchFilter(List.of(140L, 2L), null, null), semi, barca)).isTrue();
    }

    @Test
    void filtersByStageAndOpponent() {
        assertThat(ComparisonService.matches(new MatchFilter(List.of(2L), "Demi-finale", null), semi, barca)).isTrue();
        assertThat(ComparisonService.matches(new MatchFilter(null, "Finale", null), semi, barca)).isFalse();
        assertThat(ComparisonService.matches(new MatchFilter(null, null, 505L), semi, barca)).isTrue();
        // Vu depuis l'Inter, l'adversaire est Barcelone
        assertThat(ComparisonService.matches(new MatchFilter(null, null, 505L), semi, inter)).isFalse();
    }
}

package ch.scoutlab.comparison;

import ch.scoutlab.analytics.MomentAnalyzer;
import ch.scoutlab.domain.PlayerMatchStat;
import ch.scoutlab.domain.StatBlock;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BigPerformanceTest {

    private static PlayerMatchStat match(Double rating, int goals, int assists) {
        return new PlayerMatchStat(null, null, null, null, rating,
                null, StatBlock.builder().minutes(90).goals(goals).assists(assists).build());
    }

    @Test
    void ratingOf8OrMoreIsABigPerformance() {
        assertThat(ComparisonService.isBigPerformance(match(8.1, 0, 0), List.of())).isTrue();
        assertThat(ComparisonService.isBigPerformance(match(7.4, 0, 0), List.of())).isFalse();
    }

    @Test
    void twoGoalInvolvementsIsABigPerformance() {
        assertThat(ComparisonService.isBigPerformance(match(7.2, 1, 1), List.of())).isTrue();
        assertThat(ComparisonService.isBigPerformance(match(7.2, 1, 0), List.of())).isFalse();
    }

    @Test
    void aMatchWinningGoalIsABigPerformanceEvenWithAnAverageRating() {
        var winner = new MomentAnalyzer.Moment(88, null, "But", 1, 1, 2, 1,
                List.of(MomentAnalyzer.Tag.WINNER), 2);
        assertThat(ComparisonService.isBigPerformance(match(7.0, 1, 0), List.of(winner))).isTrue();
    }
}

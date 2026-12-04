package ch.scoutlab.analytics;

import ch.scoutlab.domain.PlayerMatchStat;
import ch.scoutlab.domain.StatBlock;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StatsCalculatorTest {

    private static PlayerMatchStat match(int minutes, int goals, int passes, Integer accuracy, Double rating) {
        StatBlock s = StatBlock.builder().minutes(minutes).goals(goals).passes(passes)
                .dribblesAttempted(4).dribblesSuccess(1).build();
        return new PlayerMatchStat(null, null, null, null, rating, accuracy, s);
    }

    @Test
    void decisiveInvolvementCountsGoalsAssistsAndPenaltiesWon() {
        StatBlock s = StatBlock.builder().minutes(180).goals(1).assists(1).penaltiesWon(2).build();
        StatLine line = StatsCalculator.aggregate(List.of(new PlayerMatchStat(null, null, null, null, null, null, s)), 0);
        assertThat(line.per90().get("decisive")).isEqualTo(2.0);
        assertThat(line.per90().get("penaltiesWon")).isEqualTo(1.0);
    }

    @Test
    void currentSeasonStartsInJuly() {
        assertThat(ch.scoutlab.config.ScoutlabProperties.currentSeason(java.time.LocalDate.of(2026, 12, 3))).isEqualTo(2026);
        assertThat(ch.scoutlab.config.ScoutlabProperties.currentSeason(java.time.LocalDate.of(2027, 3, 1))).isEqualTo(2026);
        assertThat(ch.scoutlab.config.ScoutlabProperties.currentSeason(java.time.LocalDate.of(2027, 7, 1))).isEqualTo(2027);
    }

    @Test
    void valuesAreExpressedPer90Minutes() {
        // 2 buts en 180 minutes = 1 but par 90 minutes
        StatLine line = StatsCalculator.aggregate(List.of(match(90, 1, 50, 90, 7.0), match(90, 1, 50, 80, 8.0)), 270);
        assertThat(line.matches()).isEqualTo(2);
        assertThat(line.minutes()).isEqualTo(180);
        assertThat(line.per90().get("goals")).isEqualTo(1.0);
        assertThat(line.avgRating()).isEqualTo(7.5);
        assertThat(line.dribbleSuccessRate()).isEqualTo(25.0);
    }

    @Test
    void passAccuracyIsWeightedByNumberOfPasses() {
        // 90 % sur 90 passes et 50 % sur 10 passes -> 86 %, pas 70 %
        StatLine line = StatsCalculator.aggregate(List.of(match(90, 0, 90, 90, null), match(90, 0, 10, 50, null)), 0);
        assertThat(line.passAccuracy()).isEqualTo(86.0);
        assertThat(line.avgRating()).isNull();
    }

    @Test
    void smallSampleIsFlagged() {
        assertThat(StatsCalculator.aggregate(List.of(match(200, 0, 0, null, null)), 270).lowSample()).isTrue();
        assertThat(StatsCalculator.aggregate(List.of(match(90, 0, 0, null, null), match(90, 0, 0, null, null),
                match(90, 0, 0, null, null)), 270).lowSample()).isFalse();
    }

    @Test
    void emptySampleGivesZeroes() {
        StatLine line = StatsCalculator.aggregate(List.of(), 270);
        assertThat(line.minutes()).isZero();
        assertThat(line.per90().get("keyPasses")).isZero();
        assertThat(line.lowSample()).isTrue();
    }

    @Test
    void percentileCountsHalfOfTies() {
        assertThat(Percentiles.of(5, List.of(1.0, 2.0, 5.0, 9.0))).isEqualTo(63);
        assertThat(Percentiles.of(10, List.of(1.0, 2.0))).isEqualTo(100);
    }
}

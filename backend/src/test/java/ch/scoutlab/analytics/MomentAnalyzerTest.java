package ch.scoutlab.analytics;

import ch.scoutlab.analytics.MomentAnalyzer.Goal;
import ch.scoutlab.analytics.MomentAnalyzer.Moment;
import ch.scoutlab.analytics.MomentAnalyzer.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MomentAnalyzerTest {

    private static final long US = 1, THEM = 2, PLAYER = 10, MATE = 11;

    @Test
    void lateWinnerInAComebackIsWorthTwoPoints() {
        // 0-1 (20'), 1-1 egalisation du coequipier (60'), 2-1 du joueur a la 88e
        List<Goal> goals = List.of(
                new Goal(20, null, THEM, 99L, null),
                new Goal(60, null, US, MATE, PLAYER),
                new Goal(88, null, US, PLAYER, MATE));
        List<Moment> moments = MomentAnalyzer.analyse(goals, US, PLAYER, 2, 1);

        assertThat(moments).hasSize(2);
        Moment assist = moments.get(0);
        assertThat(assist.role()).isEqualTo("Passe decisive");
        assertThat(assist.tags()).contains(Tag.EQUALIZER, Tag.COMEBACK).doesNotContain(Tag.WINNER);

        Moment winner = moments.get(1);
        assertThat(winner.role()).isEqualTo("But");
        assertThat(winner.tags()).contains(Tag.GO_AHEAD, Tag.WINNER, Tag.COMEBACK, Tag.LATE);
        assertThat(winner.points()).isEqualTo(2);
        assertThat(winner.decisive()).isTrue();
    }

    @Test
    void lastMinuteEqualizerSavesOnePoint() {
        List<Goal> goals = List.of(new Goal(30, null, THEM, 99L, null), new Goal(90, 4, US, PLAYER, null));
        Moment m = MomentAnalyzer.analyse(goals, US, PLAYER, 1, 1).get(0);
        assertThat(m.tags()).contains(Tag.EQUALIZER, Tag.DRAW_SAVER, Tag.LATE);
        assertThat(m.points()).isEqualTo(1);
    }

    @Test
    void thirdGoalInA3to0IsNotDecisive() {
        List<Goal> goals = List.of(new Goal(10, null, US, MATE, null), new Goal(40, null, US, MATE, null),
                new Goal(70, null, US, PLAYER, null));
        Moment m = MomentAnalyzer.analyse(goals, US, PLAYER, 3, 0).get(0);
        assertThat(m.tags()).containsExactly(Tag.INSURANCE);
        assertThat(m.points()).isZero();
        assertThat(m.decisive()).isFalse();
    }

    @Test
    void winningGoalOfA3to1IsTaggedButWorthNoPointAlone() {
        // 1-0, 1-1, 2-1 (joueur), 3-1 : le 2e but est le but de la victoire, mais sans lui on gagne quand meme 2-1
        List<Goal> goals = List.of(new Goal(10, null, US, MATE, null), new Goal(20, null, THEM, 99L, null),
                new Goal(50, null, US, PLAYER, null), new Goal(80, null, US, MATE, null));
        Moment m = MomentAnalyzer.analyse(goals, US, PLAYER, 3, 1).get(0);
        assertThat(m.tags()).contains(Tag.WINNER);
        assertThat(m.points()).isZero();
    }
}

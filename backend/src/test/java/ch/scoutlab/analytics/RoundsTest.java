package ch.scoutlab.analytics;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RoundsTest {

    @Test
    void translatesApiFootballRounds() {
        assertThat(Rounds.label("Final")).isEqualTo("Finale");
        assertThat(Rounds.label("Semi-finals")).isEqualTo("Demi-finale");
        assertThat(Rounds.label("Quarter-finals")).isEqualTo("Quart de finale");
        assertThat(Rounds.label("Round of 16")).isEqualTo("Huitieme de finale");
        assertThat(Rounds.label("8th Finals")).isEqualTo("Huitieme de finale");
        assertThat(Rounds.label("Group Stage - 3")).isEqualTo("Phase de groupes");
        assertThat(Rounds.label("League A - 10")).isEqualTo("Phase de groupes");
        assertThat(Rounds.label("League Stage - 5")).isEqualTo("Phase de ligue");
        assertThat(Rounds.label("Regular Season - 12")).isEqualTo("Championnat · J12");
        // Format PitchAPI
        assertThat(Rounds.label("final")).isEqualTo("Finale");
        assertThat(Rounds.label("1/2")).isEqualTo("Demi-finale");
        assertThat(Rounds.label("1/4")).isEqualTo("Quart de finale");
        assertThat(Rounds.label("1/8")).isEqualTo("Huitieme de finale");
        assertThat(Rounds.label("23")).isEqualTo("Championnat · J23");
        assertThat(Rounds.label("League Stage - Round 3")).isEqualTo("Phase de ligue");
    }
}

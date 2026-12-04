package ch.scoutlab.ingest.pitch;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NamesTest {

    @Test
    void sameTeamWrittenDifferently() {
        assertThat(Names.same("Atlético de Madrid", "Atletico Madrid")).isTrue();
        assertThat(Names.same("FC Barcelona", "Barcelona")).isTrue();
        assertThat(Names.same("Real Madrid", "Atletico Madrid")).isFalse();
    }

    @Test
    void sameplayerWithAccents() {
        assertThat(Names.same("Arda Güler", "Arda Guler")).isTrue();
        assertThat(Names.same("Pedri", "pedri")).isTrue();
    }
}

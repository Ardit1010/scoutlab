package ch.scoutlab.ingest.pitch;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CupRoundTest {

    private static PitchImportService.Comp comp(long id) {
        return PitchImportService.COMPS.stream().filter(c -> c.localId() == id).findFirst().orElseThrow();
    }

    @Test
    void numberedRoundIsAMatchdayOnlyInADomesticLeague() {
        assertThat(PitchImportService.cupRound(comp(140), "12")).isEqualTo("12");                 // Liga : journee 12
        assertThat(PitchImportService.cupRound(comp(2), "3")).isEqualTo("League Stage - 3");      // C1 : phase de ligue
        assertThat(PitchImportService.cupRound(comp(1), "2")).isEqualTo("Group Stage - 2");       // Coupe du monde
        assertThat(PitchImportService.cupRound(comp(2), "final")).isEqualTo("final");
    }
}

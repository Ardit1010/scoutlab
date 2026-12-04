package ch.scoutlab.ingest.pitch;

import ch.scoutlab.domain.Position;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PitchPositionsTest {

    private static Map<String, Object> starter(String id, double x) {
        return Map.of("player_id", id, "pitch_x", x);
    }

    @Test
    void doublePivotOfA4231StaysMidfield() {
        // 4-2-3-1 : GK 0.10, defense 0.36, pivot 0.50, meneurs 0.68, attaquant 0.87
        List<Map<String, Object>> starters = new ArrayList<>(List.of(starter("gk", 0.10), starter("dc", 0.36),
                starter("pivot", 0.50), starter("meneur", 0.68), starter("bu", 0.87)));
        Map<String, Position> pos = PitchImportService.positions(Map.of("home", Map.of("starters", starters)));
        assertThat(pos).containsEntry("gk", Position.GOALKEEPER)
                .containsEntry("dc", Position.DEFENDER)
                .containsEntry("pivot", Position.MIDFIELDER)
                .containsEntry("meneur", Position.MIDFIELDER)
                .containsEntry("bu", Position.ATTACKER);
    }
}

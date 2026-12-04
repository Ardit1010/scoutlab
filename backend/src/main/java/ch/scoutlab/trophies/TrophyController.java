package ch.scoutlab.trophies;

import ch.scoutlab.trophies.TrophyService.TrophiesDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TrophyController {

    private final TrophyService service;

    public TrophyController(TrophyService service) {
        this.service = service;
    }

    /** Trophees collectifs (API-Football) et individuels (Wikidata). Gratuit, mis en cache 12 h. */
    @GetMapping("/api/players/{playerId}/trophies")
    public TrophiesDto trophies(@PathVariable Long playerId) {
        return service.get(playerId);
    }
}

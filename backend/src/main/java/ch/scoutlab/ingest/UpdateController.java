package ch.scoutlab.ingest;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Mise a jour a la demande (protegee par le mot de passe admin).
 * En ligne, l'hebergement gratuit se met en veille : la tache de nuit ne peut pas se declencher seule,
 * c'est donc une tache planifiee GitHub Actions qui appelle cette adresse chaque nuit.
 */
@RestController
public class UpdateController {

    private final ImportService importer;

    public UpdateController(ImportService importer) {
        this.importer = importer;
    }

    @PostMapping("/api/admin/update")
    public Map<String, List<String>> update() {
        return Map.of("messages", importer.updateFollowedPlayers().stream().map(r -> r.message()).toList());
    }
}

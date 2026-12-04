package ch.scoutlab.ingest;

import ch.scoutlab.config.ScoutlabProperties;
import ch.scoutlab.ingest.api.ApiFootballClient.ApiFootballException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Garde les donnees a jour : chaque nuit, importe les classements et les nouveaux matchs
 * des joueurs suivis. Ne fait rien sans cle API ou en mode demo.
 */
@Component
public class NightlyUpdateJob {

    private static final Logger log = LoggerFactory.getLogger(NightlyUpdateJob.class);

    private final ImportService importer;
    private final DatasetService dataset;
    private final ScoutlabProperties props;

    public NightlyUpdateJob(ImportService importer, DatasetService dataset, ScoutlabProperties props) {
        this.importer = importer;
        this.dataset = dataset;
        this.props = props;
    }

    @Scheduled(cron = "${scoutlab.update-cron:0 0 4 * * *}")
    public void run() {
        if (!props.apiFootball().hasKey() || !DatasetService.API.equals(dataset.current())) return;
        try {
            importer.updateFollowedPlayers()
                    .forEach(r -> log.info("Mise a jour nocturne : {}", r.message()));
        } catch (ApiFootballException e) {
            log.warn("Mise a jour nocturne interrompue : {}", e.getMessage());
        }
    }
}

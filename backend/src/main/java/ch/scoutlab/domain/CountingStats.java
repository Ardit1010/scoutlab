package ch.scoutlab.domain;

/**
 * Statistiques "de comptage" communes a un match et a une saison complete.
 * Permet d'appliquer les memes calculs (par 90 minutes, percentiles) aux deux.
 */
public interface CountingStats {
    int getMinutes();
    int getGoals();
    int getAssists();
    int getShots();
    int getShotsOn();
    int getPasses();
    int getKeyPasses();
    int getDribblesAttempted();
    int getDribblesSuccess();
    int getTackles();
    int getInterceptions();
    int getDuels();
    int getDuelsWon();
    int getFoulsDrawn();
    int getPenaltiesWon();
}

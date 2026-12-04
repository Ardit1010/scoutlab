package ch.scoutlab.domain;

import jakarta.persistence.Embeddable;

/**
 * Bloc de statistiques de comptage, reutilise par les stats d'un match et celles d'une saison.
 */
@Embeddable
public class StatBlock implements CountingStats {

    private int minutes;
    private int goals;
    private int assists;
    private int shots;
    private int shotsOn;
    private int passes;
    private int keyPasses;
    private int dribblesAttempted;
    private int dribblesSuccess;
    private int tackles;
    private int interceptions;
    private int duels;
    private int duelsWon;
    private int foulsDrawn;
    private int penaltiesWon;

    protected StatBlock() {
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override public int getMinutes() { return minutes; }
    @Override public int getGoals() { return goals; }
    @Override public int getAssists() { return assists; }
    @Override public int getShots() { return shots; }
    @Override public int getShotsOn() { return shotsOn; }
    @Override public int getPasses() { return passes; }
    @Override public int getKeyPasses() { return keyPasses; }
    @Override public int getDribblesAttempted() { return dribblesAttempted; }
    @Override public int getDribblesSuccess() { return dribblesSuccess; }
    @Override public int getTackles() { return tackles; }
    @Override public int getInterceptions() { return interceptions; }
    @Override public int getDuels() { return duels; }
    @Override public int getDuelsWon() { return duelsWon; }
    @Override public int getFoulsDrawn() { return foulsDrawn; }
    @Override public int getPenaltiesWon() { return penaltiesWon; }

    public static final class Builder {
        private final StatBlock s = new StatBlock();

        public Builder minutes(Integer v) { s.minutes = nz(v); return this; }
        public Builder goals(Integer v) { s.goals = nz(v); return this; }
        public Builder assists(Integer v) { s.assists = nz(v); return this; }
        public Builder shots(Integer v) { s.shots = nz(v); return this; }
        public Builder shotsOn(Integer v) { s.shotsOn = nz(v); return this; }
        public Builder passes(Integer v) { s.passes = nz(v); return this; }
        public Builder keyPasses(Integer v) { s.keyPasses = nz(v); return this; }
        public Builder dribblesAttempted(Integer v) { s.dribblesAttempted = nz(v); return this; }
        public Builder dribblesSuccess(Integer v) { s.dribblesSuccess = nz(v); return this; }
        public Builder tackles(Integer v) { s.tackles = nz(v); return this; }
        public Builder interceptions(Integer v) { s.interceptions = nz(v); return this; }
        public Builder duels(Integer v) { s.duels = nz(v); return this; }
        public Builder duelsWon(Integer v) { s.duelsWon = nz(v); return this; }
        public Builder foulsDrawn(Integer v) { s.foulsDrawn = nz(v); return this; }
        public Builder penaltiesWon(Integer v) { s.penaltiesWon = nz(v); return this; }

        public StatBlock build() { return s; }

        private static int nz(Integer v) { return v == null ? 0 : v; }
    }
}

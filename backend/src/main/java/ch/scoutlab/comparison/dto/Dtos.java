package ch.scoutlab.comparison.dto;

import ch.scoutlab.analytics.StatLine;
import ch.scoutlab.domain.Player;
import ch.scoutlab.domain.Team;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Objets renvoyes par l'API REST (jamais les entites JPA directement).
 */
public final class Dtos {

    private Dtos() {
    }

    public record TeamDto(Long id, String name, String logo) {
        public static TeamDto from(Team t) {
            return t == null ? null : new TeamDto(t.getId(), t.getName(), t.getLogo());
        }
    }

    public record PlayerDto(Long id, String name, String fullName, Integer age, String nationality,
                            String photo, String position, TeamDto team) {
        public static PlayerDto from(Player p) {
            return new PlayerDto(p.getId(), p.getName(), p.getFullName(), p.getAge(), p.getNationality(),
                    p.getPhoto(), p.getPosition() == null ? null : p.getPosition().label(), TeamDto.from(p.getTeam()));
        }
    }

    /**
     * @param bigMatch   vrai si c'est un grand match
     * @param bigReasons pourquoi : "Demi-finale", "Top 5 La Liga", "Grosse selection"...
     */
    public record MatchDto(Long fixtureId, int season, Instant kickoff, String competition, String round,
                           String stage, TeamDto opponent,
                           String opponentRank, boolean home, String score, String result, boolean bigMatch,
                           boolean bigPerf, List<String> bigReasons,
                           String position, int minutes, int goals, int assists, int penaltiesWon, int keyPasses,
                           int shots, int dribbles, int foulsDrawn, Double rating) {
    }

    /** Part du temps de jeu passee a un poste. */
    public record PositionShare(String code, String label, int matches, int minutes, int percent) {
    }

    public record PercentileDto(String league, String position, int poolSize, Map<String, Integer> values) {
    }

    /**
     * Influence sur le jeu : part des actions de l'equipe realisees par le joueur PENDANT qu'il est sur le terrain
     * (0.25 = un quart des passes de l'equipe passent par lui).
     */
    public record InfluenceDto(Double passShare, Double keyPassShare, Double shotShare, Double goalInvolvement,
                               int matchesWithData) {
    }

    /** Bilan d'une equipe sur un ensemble de matchs. */
    public record TeamRecord(int matches, int wins, int draws, int losses, int goalsFor, int goalsAgainst) {
    }

    /** Resultats de son equipe quand il joue et quand il ne joue pas. */
    public record PresenceDto(TeamRecord with, TeamRecord without) {
    }

    /** Un moment ou le joueur a marque ou fait marquer. */
    public record MomentDto(Long fixtureId, Instant kickoff, String competition, String round, String opponent,
                            boolean bigMatch, boolean bigPerf, List<String> bigReasons, String minute, String role,
                            String scoreBefore, String scoreAfter, String finalScore, List<String> tags,
                            int points, boolean decisive) {
    }

    public record PlayerComparisonDto(PlayerDto player, List<PositionShare> positions, String mainPosition,
                                      StatLine all, StatLine big, StatLine others, StatLine perf, StatLine key,
                                      Map<String, InfluenceDto> influence,
                                      Map<String, PresenceDto> presence,
                                      PercentileDto percentiles, List<MatchDto> matches, List<MomentDto> moments) {
    }

    /**
     * @param positionFilter   poste applique (null = tous les matchs)
     * @param commonPositions  postes occupes par les deux joueurs, proposes comme filtre
     * @param samePosition     vrai si les deux joueurs jouent principalement au meme poste
     */
    public record ComparisonDto(List<Integer> seasons, String dataset, String bigTeamRule, String positionFilter,
                                List<PositionShare> commonPositions, boolean samePosition,
                                List<PlayerComparisonDto> players, MatchFilter activeFilter, FilterOptions filterOptions) {
    }

    /**
     * Filtre choisi par l'utilisateur (vide / null = pas de filtre sur ce critere).
     *
     * @param competitionIds une ou plusieurs competitions (ex. Liga + Ligue des champions)
     */
    public record MatchFilter(List<Long> competitionIds, String stage, Long opponentId) {
        public MatchFilter {
            competitionIds = competitionIds == null ? List.of() : List.copyOf(competitionIds);
        }

        public boolean isEmpty() {
            return competitionIds.isEmpty() && stage == null && opponentId == null;
        }
    }

    /** Une valeur possible d'un filtre, avec le nombre de matchs des deux joueurs concernes. */
    public record FilterOption(String id, String label, int matches, boolean big) {
    }

    public record FilterOptions(List<FilterOption> competitions, List<FilterOption> stages, List<FilterOption> opponents) {
    }

    /**
     * @param seasons          saisons configurees (par defaut les 3 saisons gratuites d'API-Football)
     * @param availableSeasons saisons pour lesquelles on a des matchs en base
     */
    public record MetaDto(String dataset, int season, List<Integer> seasons, List<Integer> availableSeasons,
                          int bigTeamTopN, String bigTeamRule, boolean apiKeyConfigured, boolean pitchKeyConfigured) {
    }
}

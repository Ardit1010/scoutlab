package ch.scoutlab.analytics;

import ch.scoutlab.domain.Fixture;
import ch.scoutlab.domain.Standing;
import ch.scoutlab.domain.Team;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Regle "grand match" pour une saison. Un match est grand si au moins une raison s'applique :
 * <ol>
 *   <li>l'adversaire est dans le top N de l'un des 5 grands championnats (en championnat, coupe ou Ligue des champions) ;</li>
 *   <li>l'adversaire est une grosse selection nationale ;</li>
 *   <li>c'est un grand moment : quart de finale, demi-finale ou finale, quel que soit l'adversaire.</li>
 * </ol>
 */
public final class BigMatchRule {

    public record TeamRank(String leagueName, int rank, boolean big5) {
    }

    /** Ce qui peut faire d'un match un grand match ; l'utilisateur choisit lesquels comptent. */
    public enum Criterion { OPPONENT, NATION, STAGE }

    private final int topN;
    private final Set<String> bigNations;
    private final Set<Stage> bigStages;
    private final Set<Criterion> criteria;
    private final Map<Long, TeamRank> ranksByTeam = new HashMap<>();

    public BigMatchRule(int topN, Collection<Standing> standings, Collection<String> bigNations, Collection<Stage> bigStages) {
        this(topN, standings, bigNations, bigStages, java.util.EnumSet.allOf(Criterion.class));
    }

    public BigMatchRule(int topN, Collection<Standing> standings, Collection<String> bigNations, Collection<Stage> bigStages,
                        Collection<Criterion> criteria) {
        this.criteria = criteria.isEmpty() ? java.util.EnumSet.allOf(Criterion.class) : java.util.EnumSet.copyOf(criteria);
        this.topN = topN;
        this.bigNations = bigNations.stream().map(BigMatchRule::normalize).collect(Collectors.toSet());
        this.bigStages = Set.copyOf(bigStages);
        for (Standing s : standings) {
            ranksByTeam.put(s.getTeam().getId(),
                    new TeamRank(s.getLeague().getName(), s.getRank(), s.getLeague().isBig5()));
        }
    }

    /** Raisons pour lesquelles ce match est un grand match pour l'equipe donnee (vide = match "normal"). */
    public List<String> reasons(Fixture fixture, Team team) {
        Team opponent = fixture.opponentOf(team);
        List<String> reasons = new ArrayList<>();
        Stage stage = Stage.of(fixture.getRound());
        if (criteria.contains(Criterion.STAGE) && stage != null && bigStages.contains(stage)) {
            reasons.add(stage.label());
        }
        if (criteria.contains(Criterion.OPPONENT)) {
            rankOf(opponent).filter(r -> r.big5() && r.rank() <= topN)
                    .ifPresent(r -> reasons.add("Top " + topN + " " + r.leagueName()));
        }
        if (criteria.contains(Criterion.NATION) && isBigNation(opponent)) {
            reasons.add("Grosse selection");
        }
        return reasons;
    }

    public boolean isBigClub(Team team) {
        return rankOf(team).map(r -> r.big5() && r.rank() <= topN).orElse(false);
    }

    public boolean isBigNation(Team team) {
        return team.getName() != null && bigNations.contains(normalize(team.getName()));
    }

    public Optional<TeamRank> rankOf(Team team) {
        return Optional.ofNullable(ranksByTeam.get(team.getId()));
    }

    /** "Turkiye", "Türkiye" et "TURKIYE" sont consideres comme identiques. */
    static String normalize(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
    }
}

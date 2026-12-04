package ch.scoutlab.analytics;

import ch.scoutlab.domain.Fixture;
import ch.scoutlab.domain.League;
import ch.scoutlab.domain.Standing;
import ch.scoutlab.domain.Team;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BigMatchRuleTest {

    private final League premierLeague = new League(League.PREMIER_LEAGUE, "Premier League", "England", true);
    private final League portugal = new League(94L, "Primeira Liga", "Portugal", false);
    private final League cup = new League(2L, "UEFA Champions League", "World", false);

    private final Team barca = new Team(529L, "Barcelona", null);
    private final Team liverpool = new Team(40L, "Liverpool", null);
    private final Team villa = new Team(66L, "Aston Villa", null);
    private final Team benfica = new Team(211L, "Benfica", null);
    private final Team spain = new Team(9L, "Spain", null);
    private final Team france = new Team(2L, "France", null);
    private final Team wales = new Team(767L, "Wales", null);

    private final BigMatchRule rule = new BigMatchRule(5,
            List.of(new Standing(premierLeague, 2026, liverpool, 1),
                    new Standing(premierLeague, 2026, villa, 6),
                    new Standing(portugal, 2026, benfica, 1)),
            List.of("France", "Spain", "Türkiye"),
            List.of(Stage.QUARTER, Stage.SEMI, Stage.FINAL));

    private Fixture match(Team home, Team away, String round) {
        return new Fixture(1L, Instant.now(), 2026, round, cup, home, away, 1, 0);
    }

    @Test
    void topFiveOpponentOfABig5LeagueIsBig() {
        assertThat(rule.reasons(match(barca, liverpool, "League Stage - 3"), barca)).containsExactly("Top 5 Premier League");
    }

    @Test
    void sixthPlaceOrLeaderOutsideBig5IsNotBig() {
        assertThat(rule.reasons(match(barca, villa, "League Stage - 3"), barca)).isEmpty();
        assertThat(rule.reasons(match(barca, benfica, "League Stage - 3"), barca)).isEmpty();
    }

    @Test
    void aSemiFinalIsBigWhateverTheOpponent() {
        assertThat(rule.reasons(match(barca, villa, "Semi-finals"), barca)).containsExactly("Demi-finale");
    }

    @Test
    void reasonsCanAddUp() {
        assertThat(rule.reasons(match(liverpool, barca, "Final"), barca)).containsExactly("Finale", "Top 5 Premier League");
    }

    @Test
    void bigNationalTeamIsBigAndAccentsAreIgnored() {
        assertThat(rule.reasons(match(spain, france, "Group A - 1"), spain)).containsExactly("Grosse selection");
        assertThat(rule.isBigNation(new Team(777L, "Turkiye", null))).isTrue();
        assertThat(rule.reasons(match(spain, wales, "Group A - 2"), spain)).isEmpty();
    }

    @Test
    void userCanKeepOnlyBigOpponents() {
        BigMatchRule onlyOpponents = new BigMatchRule(5,
                List.of(new Standing(premierLeague, 2026, liverpool, 1), new Standing(premierLeague, 2026, villa, 6)),
                List.of("France", "Spain"), List.of(Stage.QUARTER, Stage.SEMI, Stage.FINAL),
                List.of(BigMatchRule.Criterion.OPPONENT));
        // La demi-finale contre Aston Villa (6e) ne compte plus : seul l'adversaire compte
        assertThat(onlyOpponents.reasons(match(barca, villa, "Semi-finals"), barca)).isEmpty();
        assertThat(onlyOpponents.reasons(match(barca, liverpool, "Semi-finals"), barca)).containsExactly("Top 5 Premier League");
        assertThat(onlyOpponents.reasons(match(spain, france, "Group A - 1"), spain)).isEmpty();
    }

    @Test
    void stagesAreParsedWithoutConfusingRoundOf16WithAFinal() {
        assertThat(Stage.of("Quarter-finals")).isEqualTo(Stage.QUARTER);
        assertThat(Stage.of("Semi-finals")).isEqualTo(Stage.SEMI);
        assertThat(Stage.of("Final")).isEqualTo(Stage.FINAL);
        assertThat(Stage.of("Demi-finale")).isEqualTo(Stage.SEMI);
        assertThat(Stage.of("8th Finals")).isNull();
        assertThat(Stage.of("Round of 16")).isNull();
        assertThat(Stage.of("Regular Season - 12")).isNull();
    }
}

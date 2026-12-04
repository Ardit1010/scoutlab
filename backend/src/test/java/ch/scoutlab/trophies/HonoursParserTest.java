package ch.scoutlab.trophies;

import ch.scoutlab.trophies.HonoursParser.Honours;
import ch.scoutlab.trophies.HonoursParser.Title;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HonoursParserTest {

    // Extrait au format reel d'une section "Honours" de Wikipedia
    private static final String WIKITEXT = """
            ==Honours==
            '''Barcelona'''
            *[[La Liga]]: [[2022–23 La Liga|2022–23]],<ref>{{cite web |title=Squad |url=https://example.org}}</ref> [[2024–25 La Liga|2024–25]]
            *[[Copa del Rey]]: [[2020–21 Copa del Rey|2020–21]],<ref name="cup21"/> 2024–25

            '''Spain U23'''
            *[[Football at the Summer Olympics|Summer Olympic]] Silver Medal: [[Football at the 2020 Summer Olympics – Men's tournament|2020]]

            '''Spain'''
            *[[UEFA European Championship]]: [[UEFA Euro 2024|2024]]<ref>{{cite web |title=Spain 2–1 England}}</ref>
            *[[UEFA Nations League]]: runner-up: [[2024–25 UEFA Nations League|2024–25]]

            '''Individual'''
            *[[Golden Boy (award)|Golden Boy]]: 2021<ref name=":1">{{cite news|title=x}}</ref>
            *[[Kopa Trophy]]: 2021;<ref name="2021 Ballon d'Or"/> third place: [[2023 Ballon d'Or#Kopa Trophy|2023]]
            """;

    @Test
    void sortsClubNationalAndIndividualHonours() {
        Honours h = HonoursParser.parse(WIKITEXT);

        assertThat(h.club()).hasSize(1);
        assertThat(h.club().get(0).team()).isEqualTo("Barcelona");
        assertThat(h.club().get(0).titles()).containsExactly(
                new Title("La Liga", "Vainqueur", java.util.List.of("2022–23", "2024–25")),
                new Title("Copa del Rey", "Vainqueur", java.util.List.of("2020–21", "2024–25")));

        assertThat(h.national()).extracting(HonoursParser.TrophyGroup::team).containsExactly("Spain U23", "Spain");
        assertThat(h.national().get(1).titles()).containsExactly(
                new Title("UEFA European Championship", "Vainqueur", java.util.List.of("2024")),
                new Title("UEFA Nations League", "Finaliste", java.util.List.of("2024–25")));

        assertThat(h.individual()).containsExactly(
                new Title("Golden Boy", "Vainqueur", java.util.List.of("2021")),
                new Title("Kopa Trophy", "Vainqueur", java.util.List.of("2021")),
                new Title("Kopa Trophy", "3e place", java.util.List.of("2023")));
    }

    @Test
    void silverMedalIsNotATitleAndSeasonsWithoutCommaAreSplit() {
        assertThat(HonoursParser.titles("Summer Olympic Silver Medal", "2020"))
                .containsExactly(new Title("Summer Olympic Silver Medal", "Finaliste", java.util.List.of("2020")));
        assertThat(HonoursParser.titles("La Liga Team of the Season", "2022–23, 2024–25 2025–26").get(0).seasons())
                .containsExactly("2022–23", "2024–25", "2025–26");
        assertThat(HonoursParser.titles("La Liga Player of the Month", "October 2024").get(0).seasons())
                .containsExactly("October 2024");
    }

    @Test
    void recognisesNationalTeams() {
        assertThat(HonoursParser.isNation("turkey")).isTrue();
        assertThat(HonoursParser.isNation("germany u21")).isTrue();
        assertThat(HonoursParser.isNation("real madrid")).isFalse();
        assertThat(HonoursParser.isNation("bayern munich")).isFalse();
    }
}

package ch.scoutlab.analytics;

import ch.scoutlab.config.ScoutlabProperties;
import ch.scoutlab.repository.StandingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.stream.Collectors;

@Service
public class BigMatchService {

    private final StandingRepository standings;
    private final ScoutlabProperties props;

    public BigMatchService(StandingRepository standings, ScoutlabProperties props) {
        this.standings = standings;
        this.props = props;
    }

    @Transactional(readOnly = true)
    public BigMatchRule ruleFor(int season) {
        return ruleFor(season, java.util.EnumSet.allOf(BigMatchRule.Criterion.class));
    }

    /** Regle limitee aux criteres choisis (ex. uniquement "adversaire du top 5"). */
    @Transactional(readOnly = true)
    public BigMatchRule ruleFor(int season, java.util.Collection<BigMatchRule.Criterion> criteria) {
        return new BigMatchRule(props.bigTeamTopN(), standings.findAllBySeason(season),
                props.bigNationalTeams(), props.bigStages(), criteria);
    }

    public String describe() {
        String stages = props.bigStages().stream().map(s -> s.label().toLowerCase()).collect(Collectors.joining(", "));
        return "un adversaire du top " + props.bigTeamTopN()
                + " des 5 grands championnats (Liga, Premier League, Serie A, Bundesliga, Ligue 1), une grosse selection ("
                + String.join(", ", props.bigNationalTeams()) + "), ou un grand moment (" + stages
                + "), quelle que soit la competition.";
    }
}

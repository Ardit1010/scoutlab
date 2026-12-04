package ch.scoutlab.comparison;

import ch.scoutlab.analytics.BigMatchService;
import ch.scoutlab.comparison.dto.Dtos.ComparisonDto;
import ch.scoutlab.comparison.dto.Dtos.MetaDto;
import ch.scoutlab.comparison.dto.Dtos.PlayerDto;
import ch.scoutlab.config.ScoutlabProperties;
import ch.scoutlab.domain.Position;
import ch.scoutlab.ingest.DatasetService;
import ch.scoutlab.repository.FixtureRepository;
import ch.scoutlab.repository.PlayerRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ComparisonController {

    private final ComparisonService comparison;
    private final PlayerRepository players;
    private final BigMatchService bigMatches;
    private final DatasetService dataset;
    private final ScoutlabProperties props;
    private final FixtureRepository fixtures;

    public ComparisonController(ComparisonService comparison, PlayerRepository players, BigMatchService bigMatches,
                                DatasetService dataset, ScoutlabProperties props, FixtureRepository fixtures) {
        this.fixtures = fixtures;
        this.comparison = comparison;
        this.players = players;
        this.bigMatches = bigMatches;
        this.dataset = dataset;
        this.props = props;
    }

    @GetMapping("/meta")
    @Transactional(readOnly = true)
    public MetaDto meta() {
        return new MetaDto(dataset.current(), props.effectiveSeason(), props.seasonList(), fixtures.findSeasons(),
                props.bigTeamTopN(), bigMatches.describe(), props.apiFootball().hasKey(), props.pitchApi().hasKey());
    }

    @GetMapping("/players/search")
    @Transactional(readOnly = true)
    public List<PlayerDto> search(@RequestParam String q) {
        if (q.isBlank()) return List.of();
        // Meme normalisation que Player.searchName : sans accents, en minuscules
        String normalized = java.text.Normalizer.normalize(q.trim(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT);
        return players.searchComparable(normalized, PageRequest.of(0, 15)).stream().map(PlayerDto::from).toList();
    }

    /** Exemple : /api/compare?players=1,2&seasons=2023,2024 (sans seasons : toutes les saisons configurees) */
    @GetMapping("/compare")
    public ComparisonDto compare(@RequestParam List<Long> players,
                                 @RequestParam(required = false) List<Integer> seasons,
                                 @RequestParam(required = false) Position position,
                                 @RequestParam(required = false) List<Long> competition,
                                 @RequestParam(required = false) String stage,
                                 @RequestParam(required = false) Long opponent,
                                 @RequestParam(required = false) List<ch.scoutlab.analytics.BigMatchRule.Criterion> big) {
        if (players.size() != 2 || players.get(0).equals(players.get(1))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choisissez deux joueurs differents.");
        }
        return comparison.compare(players, seasons, position,
                new ch.scoutlab.comparison.dto.Dtos.MatchFilter(competition, stage, opponent),
                big == null ? List.of() : big);
    }
}

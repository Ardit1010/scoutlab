package ch.scoutlab.trophies;

import ch.scoutlab.config.ScoutlabProperties;
import ch.scoutlab.domain.Player;
import ch.scoutlab.ingest.api.ApiFootballClient;
import ch.scoutlab.repository.PlayerRepository;
import ch.scoutlab.trophies.HonoursParser.Honours;
import ch.scoutlab.trophies.HonoursParser.Title;
import ch.scoutlab.trophies.HonoursParser.TrophyGroup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Palmares d'un joueur, gratuit :
 * 1. Wikipedia (section "Honours") : club, selection et individuel - la source la plus complete ;
 * 2. a defaut : API-Football /trophies (club + selection) et Wikidata (individuel).
 */
@Service
public class TrophyService {

    private static final Logger log = LoggerFactory.getLogger(TrophyService.class);
    private static final Duration CACHE = Duration.ofHours(12);

    /**
     * @param source "wikipedia" ou "api" ; sourceUrl = lien vers l'article Wikipedia utilise
     */
    public record TrophiesDto(Long playerId, List<TrophyGroup> club, List<TrophyGroup> national, List<Title> individual,
                              String source, String sourceUrl, String note) {
    }

    private record Cached(Instant at, TrophiesDto dto) {
    }

    private final WikidataClient wiki;
    private final ApiFootballClient api;
    private final PlayerRepository players;
    private final TransactionTemplate tx;
    private final ScoutlabProperties props;
    private final Map<Long, Cached> cache = new ConcurrentHashMap<>();

    public TrophyService(WikidataClient wiki, ApiFootballClient api, PlayerRepository players,
                         TransactionTemplate tx, ScoutlabProperties props) {
        this.wiki = wiki;
        this.api = api;
        this.players = players;
        this.tx = tx;
        this.props = props;
    }

    public TrophiesDto get(Long playerId) {
        Cached c = cache.get(playerId);
        if (c != null && c.at().isAfter(Instant.now().minus(CACHE))) return c.dto();
        TrophiesDto dto = compute(playerId);
        cache.put(playerId, new Cached(Instant.now(), dto));
        return dto;
    }

    private TrophiesDto compute(Long playerId) {
        Player p = tx.execute(st -> players.findWithTeam(playerId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Joueur inconnu : " + playerId)));
        var names = new LinkedHashSet<String>();
        names.add(p.getFullName());
        names.add(p.getName());

        String qid = null;
        try {
            qid = wiki.findFootballer(names).orElse(null);
            String title = qid == null ? null : wiki.englishWikipediaTitle(qid).orElse(null);
            if (title != null) {
                Honours h = wiki.honoursWikitext(title).map(HonoursParser::parse).orElse(null);
                if (h != null && !h.isEmpty()) {
                    String url = "https://en.wikipedia.org/wiki/" + title.replace(' ', '_');
                    return new TrophiesDto(playerId, h.club(), h.national(), h.individual(), "wikipedia", url, null);
                }
            }
        } catch (RuntimeException e) {
            log.warn("Wikipedia indisponible pour {} : {}", p.getName(), e.getMessage());
        }
        return fallback(p, qid);
    }

    /** Sans palmares Wikipedia : titres API-Football + distinctions Wikidata. */
    private TrophiesDto fallback(Player p, String qid) {
        List<TrophyGroup> club = new ArrayList<>();
        String note = "Pas de palmares Wikipedia trouve pour ce joueur.";
        if (p.getId() > 0 && p.getId() < 9_000_000_000L && props.apiFootball().hasKey()) {
            try {
                Map<String, List<Title>> byCountry = new LinkedHashMap<>();
                for (var t : api.trophiesOfPlayer(p.getId())) {
                    if (!"Winner".equalsIgnoreCase(t.place())) continue;
                    byCountry.computeIfAbsent(t.country() == null ? "Autres" : t.country(), k -> new ArrayList<>())
                            .add(new Title(t.league(), "Vainqueur", List.of(t.season())));
                }
                byCountry.forEach((k, v) -> club.add(new TrophyGroup(k, v)));
            } catch (RuntimeException e) {
                note += " Titres API-Football indisponibles : " + e.getMessage();
            }
        }
        List<Title> individual = new ArrayList<>();
        try {
            if (qid != null) {
                wiki.awards(qid).forEach(a -> individual.add(new Title(a.name(), "Vainqueur",
                        a.year() == null ? List.of() : List.of(a.year()))));
            }
        } catch (RuntimeException e) {
            log.debug("Wikidata indisponible : {}", e.getMessage());
        }
        return new TrophiesDto(p.getId(), club, List.of(), individual, "api", null, note);
    }
}

package ch.scoutlab.trophies;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Wikidata : base de connaissances publique, GRATUITE et sans cle.
 * Utilisee pour les distinctions individuelles (Ballon d'Or, Golden Boy, trophee Kopa...).
 */
@Component
public class WikidataClient {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {};

    public record Award(String name, String year) {
    }

    private final RestClient http = RestClient.builder()
            // Wikimedia demande un User-Agent qui identifie l'application
            .defaultHeader("User-Agent", "ScoutLab/0.1 (projet etudiant d'analyse football)")
            .build();

    /** Identifiant Wikidata du joueur (premier resultat decrit comme footballeur). */
    public Optional<String> findFootballer(Collection<String> names) {
        for (String name : names) {
            if (name == null || name.isBlank()) continue;
            Map<String, Object> res = http.get()
                    .uri("https://www.wikidata.org/w/api.php?action=wbsearchentities&search={q}&language=en&uselang=en&format=json&type=item&limit=10", name)
                    .retrieve().body(MAP);
            for (Map<String, Object> hit : list(res == null ? null : res.get("search"))) {
                String desc = String.valueOf(hit.getOrDefault("description", "")).toLowerCase();
                if (desc.contains("football") || desc.contains("soccer")) return Optional.of((String) hit.get("id"));
            }
        }
        return Optional.empty();
    }

    /** Titre de l'article Wikipedia en anglais (ex. "Pedri"), ou vide. */
    public Optional<String> englishWikipediaTitle(String qid) {
        Map<String, Object> res = http.get()
                .uri("https://www.wikidata.org/w/api.php?action=wbgetentities&ids={id}&props=sitelinks&sitefilter=enwiki&format=json", qid)
                .retrieve().body(MAP);
        Object title = map(map(map(map(map(res).get("entities")).get(qid)).get("sitelinks")).get("enwiki")).get("title");
        return Optional.ofNullable((String) title);
    }

    /** Wikitext de la section "Honours" (palmares) de l'article Wikipedia, ou vide. */
    public Optional<String> honoursWikitext(String title) {
        Map<String, Object> sections = http.get()
                .uri("https://en.wikipedia.org/w/api.php?action=parse&page={t}&prop=sections&format=json&redirects=1", title)
                .retrieve().body(MAP);
        String index = null;
        for (Map<String, Object> s : list(map(map(sections).get("parse")).get("sections"))) {
            if (String.valueOf(s.get("line")).toLowerCase().startsWith("honours")) {
                index = String.valueOf(s.get("index"));
                break;
            }
        }
        if (index == null) return Optional.empty();
        Map<String, Object> res = http.get()
                .uri("https://en.wikipedia.org/w/api.php?action=parse&page={t}&prop=wikitext&section={i}&format=json&redirects=1", title, index)
                .retrieve().body(MAP);
        return Optional.ofNullable((String) map(map(map(res).get("parse")).get("wikitext")).get("*"));
    }

    /** Distinctions individuelles (propriete P166 "distinction recue"), avec l'annee si connue. */
    public List<Award> awards(String qid) {
        String query = "SELECT ?awardLabel ?date WHERE { wd:" + qid + " p:P166 ?st . ?st ps:P166 ?award ."
                + " OPTIONAL { ?st pq:P585 ?date } SERVICE wikibase:label { bd:serviceParam wikibase:language \"fr,en\". } }";
        Map<String, Object> res = http.get().uri("https://query.wikidata.org/sparql?format=json&query={q}", query)
                .header("Accept", "application/sparql-results+json")
                .retrieve().body(MAP);
        List<Award> awards = new ArrayList<>();
        for (Map<String, Object> b : list(map(map(res).get("results")).get("bindings"))) {
            String name = (String) map(b.get("awardLabel")).get("value");
            String date = (String) map(b.get("date")).get("value");
            awards.add(new Award(name, date == null || date.length() < 4 ? null : date.substring(0, 4)));
        }
        return awards;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o) {
        return o instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> list(Object o) {
        return o instanceof List<?> l ? (List<Map<String, Object>>) l : List.of();
    }
}

package ch.scoutlab.ingest.pitch;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Normalisation des noms pour reconnaitre la meme equipe / le meme joueur dans deux API :
 * "Atlético de Madrid" et "Atletico Madrid" -> "atletico madrid" ; "FC Barcelona" -> "barcelona".
 */
public final class Names {

    private static final Set<String> NOISE = Set.of("fc", "cf", "sc", "ac", "afc", "cd", "ud", "rcd", "sd", "ca",
            "club", "de", "del", "the", "1.", "fk", "sk");

    private Names() {
    }

    public static String normalize(String s) {
        if (s == null) return "";
        String plain = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replace('-', ' ').replace('.', ' ');
        return Arrays.stream(plain.split("\\s+"))
                .filter(w -> !w.isBlank() && !NOISE.contains(w))
                .collect(Collectors.joining(" "));
    }

    public static boolean same(String a, String b) {
        String na = normalize(a), nb = normalize(b);
        return !na.isEmpty() && na.equals(nb);
    }
}

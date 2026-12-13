package com.sebo.caixavoz.catalogo;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Reconhece apenas comandos explícitos de busca por título. */
@Component
public class CatalogoVoiceParser {
    private static final Pattern PREFIX = Pattern.compile(
            "(?iu)^\\s*(?:quais\\s+(?:s(?:ã|a)o\\s+)?(?:os\\s+)?(?:livros|exemplares)\\s+de"
                    + "|consultar\\s+(?:o\\s+)?cat[aá]logo\\s+de"
                    + "|buscar\\s+livros?\\s+por\\s+t[ií]tulo\\s*[:=]?)\\s+");

    public Optional<String> titulo(String transcription) {
        if (transcription == null) {
            return Optional.empty();
        }
        String candidate = transcription.strip();
        int end = candidate.length();
        while (end > 0 && (Character.isWhitespace(candidate.charAt(end - 1))
                || ".?!".indexOf(candidate.charAt(end - 1)) >= 0)) {
            end--;
        }
        candidate = candidate.substring(0, end);

        Matcher matcher = PREFIX.matcher(candidate);
        if (!matcher.lookingAt()) {
            return Optional.empty();
        }
        String title = candidate.substring(matcher.end()).strip();
        if (title.isBlank() || title.length() > 160 || title.chars().anyMatch(Character::isISOControl)) {
            return Optional.empty();
        }
        return Optional.of(title);
    }
}

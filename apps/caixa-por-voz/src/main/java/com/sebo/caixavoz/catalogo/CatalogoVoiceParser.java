package com.sebo.caixavoz.catalogo;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Reconhece apenas comandos explícitos de busca por título. */
@Component
public class CatalogoVoiceParser {
    private static final Pattern QUERY = Pattern.compile(
            "(?iu)^\\s*(?:quais\\s+(?:s(?:ã|a)o\\s+)?(?:os\\s+)?(?:livros|exemplares)\\s+de"
                    + "|consultar\\s+(?:o\\s+)?cat[aá]logo\\s+de"
                    + "|buscar\\s+livros?\\s+por\\s+t[ií]tulo\\s*[:=]?)\\s+(.+?)\\s*[?.!]*\\s*$");

    public Optional<String> titulo(String transcription) {
        if (transcription == null) {
            return Optional.empty();
        }
        Matcher matcher = QUERY.matcher(transcription);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        String title = matcher.group(1).trim();
        if (title.isBlank() || title.length() > 160 || title.chars().anyMatch(Character::isISOControl)) {
            return Optional.empty();
        }
        return Optional.of(title);
    }
}

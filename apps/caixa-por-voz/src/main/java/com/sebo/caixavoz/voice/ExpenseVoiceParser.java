package com.sebo.caixavoz.voice;

import com.sebo.caixavoz.despesa.CategoriaDespesa;
import com.sebo.caixavoz.despesa.DespesaComando;
import com.sebo.caixavoz.despesa.DespesaInvalidaException;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class ExpenseVoiceParser {
    private static final Pattern ACTION = Pattern.compile("\\b(gastei|paguei|despesa|anotei|registrei)\\b");
    private static final Pattern CURRENCY = Pattern.compile("(?i)R\\$");
    private static final Pattern AMOUNT = Pattern.compile(
            "(?i)R\\$\\s*((?:[0-9]{1,3}(?:\\.[0-9]{3})+|[0-9]+)(?:,[0-9]{1,2})?)(?![0-9.,])");

    public AnaliseDespesaVoz analisar(String transcription) {
        if (transcription == null || transcription.isBlank()) {
            return AnaliseDespesaVoz.invalida("Não consegui identificar uma frase de despesa");
        }
        String normalized = normalize(transcription);
        if (!ACTION.matcher(normalized).find()) {
            return AnaliseDespesaVoz.naoEDespesa();
        }

        Matcher currencyMatcher = CURRENCY.matcher(normalized);
        int currencyMarkers = 0;
        while (currencyMatcher.find()) {
            currencyMarkers++;
        }
        Matcher amountMatcher = AMOUNT.matcher(transcription);
        if (currencyMarkers != 1 || !amountMatcher.find()) {
            return invalidFields();
        }
        String amountText = amountMatcher.group(1);
        if (amountMatcher.find()) {
            return invalidFields();
        }

        Set<CategoriaDespesa> categories = detectCategories(normalized);
        if (categories.size() != 1) {
            return invalidFields();
        }

        long cents;
        try {
            BigDecimal reais = new BigDecimal(amountText.replace(".", "").replace(',', '.'));
            cents = reais.multiply(BigDecimal.valueOf(100)).longValueExact();
        } catch (ArithmeticException | NumberFormatException e) {
            return invalidFields();
        }

        String description = descriptionWithoutControlWords(transcription, amountMatcher.reset());
        if (description.isBlank() || description.length() > DespesaComando.DESCRICAO_MAXIMA
                || description.chars().anyMatch(Character::isDigit)) {
            return invalidFields();
        }
        try {
            return AnaliseDespesaVoz.valida(new DespesaComando(description, categories.iterator().next(), cents));
        } catch (DespesaInvalidaException e) {
            return AnaliseDespesaVoz.invalida(e.getMessage());
        }
    }

    private Set<CategoriaDespesa> detectCategories(String normalized) {
        EnumSet<CategoriaDespesa> matches = EnumSet.noneOf(CategoriaDespesa.class);
        addIf(matches, normalized, CategoriaDespesa.EMBALAGENS, "\\bembalage(m|ns)\\b");
        addIf(matches, normalized, CategoriaDespesa.TRANSPORTE, "\\b(transporte|frete|combustivel|onibus|uber)\\b");
        addIf(matches, normalized, CategoriaDespesa.LIMPEZA, "\\blimpeza\\b");
        addIf(matches, normalized, CategoriaDespesa.ALUGUEL, "\\baluguel\\b");
        addIf(matches, normalized, CategoriaDespesa.ENERGIA, "\\b(energia|luz)\\b");
        addIf(matches, normalized, CategoriaDespesa.AGUA, "\\bagua\\b");
        addIf(matches, normalized, CategoriaDespesa.INTERNET, "\\binternet\\b");
        addIf(matches, normalized, CategoriaDespesa.MANUTENCAO, "\\b(manutencao|reparo)\\b");
        addIf(matches, normalized, CategoriaDespesa.MATERIAL_ESCRITORIO,
                "\\b(papelaria|material(\\s+de)?\\s+escritorio)\\b");
        addIf(matches, normalized, CategoriaDespesa.OUTROS, "\\boutros\\b");
        return matches;
    }

    private void addIf(Set<CategoriaDespesa> matches, String text, CategoriaDespesa category, String regex) {
        if (Pattern.compile(regex).matcher(text).find()) {
            matches.add(category);
        }
    }

    private String descriptionWithoutControlWords(String original, Matcher amountMatcher) {
        if (!amountMatcher.find()) {
            return "";
        }
        String residual = original.substring(0, amountMatcher.start()) + " " + original.substring(amountMatcher.end());
        residual = residual.replaceFirst("(?iu)^\\s*(?:eu\\s+)?(?:gastei|paguei|despesa|anotei|registrei)\\b\\s*", "");
        residual = residual.replaceFirst(
                "(?iu)^\\s*(?:uma\\s+)?(?:despesa\\b\\s*)?(?:(?:com|em|para|de|na|no)\\b\\s+)?", "");
        return residual.trim().replaceAll("^[,;:.\\s]+|[,;:.\\s]+$", "");
    }

    private String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT);
    }

    private AnaliseDespesaVoz invalidFields() {
        return AnaliseDespesaVoz.invalida(
                "Não registrei. Informe uma descrição, uma categoria clara e um único valor, por exemplo: Gastei R$ 18 com embalagens.");
    }
}

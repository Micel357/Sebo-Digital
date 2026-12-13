package com.sebo.caixavoz.despesa;

import java.text.Normalizer;
import java.util.Locale;

public enum CategoriaDespesa {
    EMBALAGENS,
    TRANSPORTE,
    LIMPEZA,
    ALUGUEL,
    ENERGIA,
    AGUA,
    INTERNET,
    MANUTENCAO,
    MATERIAL_ESCRITORIO,
    OUTROS;

    public static CategoriaDespesa parse(String valor) {
        if (valor == null || valor.trim().isEmpty()) {
            throw new DespesaInvalidaException("Categoria é obrigatória");
        }
        String normalizado = Normalizer.normalize(valor.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        try {
            return valueOf(normalizado);
        } catch (IllegalArgumentException e) {
            throw new DespesaInvalidaException("Categoria não reconhecida");
        }
    }
}

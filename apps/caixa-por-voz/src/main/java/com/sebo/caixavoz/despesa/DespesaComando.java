package com.sebo.caixavoz.despesa;

import java.text.Normalizer;

public record DespesaComando(String descricao, CategoriaDespesa categoria, long valorCentavos) {
    public static final long VALOR_MINIMO_CENTAVOS = 1L;
    public static final long VALOR_MAXIMO_CENTAVOS = 5_000_000L;
    public static final int DESCRICAO_MAXIMA = 180;

    public DespesaComando {
        if (descricao == null) {
            throw new DespesaInvalidaException("Descrição é obrigatória");
        }
        descricao = Normalizer.normalize(descricao.trim(), Normalizer.Form.NFC);
        if (descricao.isEmpty()) {
            throw new DespesaInvalidaException("Descrição é obrigatória");
        }
        if (descricao.length() > DESCRICAO_MAXIMA) {
            throw new DespesaInvalidaException("Descrição deve ter até 180 caracteres");
        }
        if (categoria == null) {
            throw new DespesaInvalidaException("Categoria é obrigatória");
        }
        if (valorCentavos < VALOR_MINIMO_CENTAVOS || valorCentavos > VALOR_MAXIMO_CENTAVOS) {
            throw new DespesaInvalidaException("Valor deve ficar entre 1 e 5000000 centavos");
        }
    }
}

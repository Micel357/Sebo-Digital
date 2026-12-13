package com.sebo.caixavoz.despesa;

import java.time.Instant;
import java.util.UUID;

public record DespesaRecibo(UUID id, String descricao, CategoriaDespesa categoria,
        long valorCentavos, Instant registradaEm) {
}

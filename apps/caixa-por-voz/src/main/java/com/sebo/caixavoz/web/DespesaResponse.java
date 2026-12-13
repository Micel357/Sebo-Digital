package com.sebo.caixavoz.web;

import com.sebo.caixavoz.despesa.DespesaRecibo;
import java.time.Instant;
import java.util.UUID;

public record DespesaResponse(UUID id, String descricao, String categoria,
        long valorCentavos, Instant registradaEm, boolean reaproveitada) {
    public static DespesaResponse from(DespesaRecibo receipt, boolean replayed) {
        return new DespesaResponse(receipt.id(), receipt.descricao(), receipt.categoria().name(),
                receipt.valorCentavos(), receipt.registradaEm(), replayed);
    }
}

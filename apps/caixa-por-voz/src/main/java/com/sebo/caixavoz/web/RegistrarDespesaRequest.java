package com.sebo.caixavoz.web;

import com.sebo.caixavoz.despesa.CategoriaDespesa;
import com.sebo.caixavoz.despesa.DespesaComando;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record RegistrarDespesaRequest(
        @NotBlank String descricao,
        @NotBlank String categoria,
        @NotNull BigDecimal valorCentavos) {

    public DespesaComando toCommand() {
        if (valorCentavos == null) {
            throw new com.sebo.caixavoz.despesa.DespesaInvalidaException("Valor em centavos é obrigatório");
        }
        final long exactCents;
        try {
            exactCents = valorCentavos.longValueExact();
        } catch (ArithmeticException e) {
            throw new com.sebo.caixavoz.despesa.DespesaInvalidaException(
                    "Valor em centavos deve ser um inteiro exato");
        }
        return new DespesaComando(descricao, CategoriaDespesa.parse(categoria), exactCents);
    }
}

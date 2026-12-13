package com.sebo.service;

import java.math.BigDecimal;
import java.util.Objects;

public class DinheiroSimulado implements EstrategiaPagamento {
    private final BigDecimal valorRecebido;

    public DinheiroSimulado(BigDecimal valorRecebido) {
        this.valorRecebido = Objects.requireNonNull(valorRecebido, "Valor recebido é obrigatório");
    }

    @Override
    public String getFormaPagamento() {
        return "Dinheiro";
    }

    @Override
    public boolean confirmar(BigDecimal valorTotal) {
        return valorRecebido.compareTo(valorTotal) >= 0;
    }
}

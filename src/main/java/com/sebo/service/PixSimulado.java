package com.sebo.service;

import java.math.BigDecimal;

public class PixSimulado implements EstrategiaPagamento {
    private final boolean aprovacaoSimulada;

    public PixSimulado(boolean aprovacaoSimulada) {
        this.aprovacaoSimulada = aprovacaoSimulada;
    }

    @Override
    public String getFormaPagamento() {
        return "Pix";
    }

    @Override
    public boolean confirmar(BigDecimal valorTotal) {
        return aprovacaoSimulada;
    }
}

package com.sebo.service;

import java.math.BigDecimal;

/** Contrato para confirmar um pagamento simulado de uma compra cadastrada. */
public interface EstrategiaPagamento {
    String getFormaPagamento();

    boolean confirmar(BigDecimal valorTotal);
}

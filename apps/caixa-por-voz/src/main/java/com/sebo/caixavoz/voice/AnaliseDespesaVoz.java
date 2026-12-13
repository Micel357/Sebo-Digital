package com.sebo.caixavoz.voice;

import com.sebo.caixavoz.despesa.DespesaComando;

public record AnaliseDespesaVoz(Tipo tipo, DespesaComando comando, String mensagem) {
    public enum Tipo {
        NAO_E_DESPESA,
        VALIDA,
        AMBIGUA_OU_INVALIDA
    }

    public static AnaliseDespesaVoz naoEDespesa() {
        return new AnaliseDespesaVoz(Tipo.NAO_E_DESPESA, null, null);
    }

    public static AnaliseDespesaVoz valida(DespesaComando comando) {
        return new AnaliseDespesaVoz(Tipo.VALIDA, comando, null);
    }

    public static AnaliseDespesaVoz invalida(String mensagem) {
        return new AnaliseDespesaVoz(Tipo.AMBIGUA_OU_INVALIDA, null, mensagem);
    }
}

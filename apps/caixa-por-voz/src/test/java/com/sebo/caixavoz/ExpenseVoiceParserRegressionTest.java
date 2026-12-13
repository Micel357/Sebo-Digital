package com.sebo.caixavoz;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sebo.caixavoz.despesa.CategoriaDespesa;
import com.sebo.caixavoz.voice.AnaliseDespesaVoz;
import com.sebo.caixavoz.voice.ExpenseVoiceParser;
import org.junit.jupiter.api.Test;

class ExpenseVoiceParserRegressionTest {
    private final ExpenseVoiceParser parser = new ExpenseVoiceParser();

    @Test
    void descricaoQueComecaComComNaoPerdeOPrefixo() {
        AnaliseDespesaVoz analysis = parser.analisar("Gastei R$ 18 combustível");

        assertEquals(AnaliseDespesaVoz.Tipo.VALIDA, analysis.tipo());
        assertEquals("combustível", analysis.comando().descricao());
        assertEquals(CategoriaDespesa.TRANSPORTE, analysis.comando().categoria());
        assertEquals(1800, analysis.comando().valorCentavos());
    }

    @Test
    void removePreposicaoComQuandoEstaSeparadaDaDescricao() {
        AnaliseDespesaVoz analysis = parser.analisar("Gastei R$ 18 com embalagens");

        assertEquals(AnaliseDespesaVoz.Tipo.VALIDA, analysis.tipo());
        assertEquals("embalagens", analysis.comando().descricao());
    }
}

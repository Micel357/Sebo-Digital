package com.sebo.caixavoz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sebo.caixavoz.catalogo.CatalogoVoiceParser;
import org.junit.jupiter.api.Test;

class CatalogoVoiceParserRegressionTest {
    private final CatalogoVoiceParser parser = new CatalogoVoiceParser();

    @Test
    void preservaTituloComEspacosEPontuacaoTerminal() {
        assertEquals("Dom Casmurro", parser.titulo("  Quais exemplares de Dom Casmurro ?  ").orElseThrow());
    }

    @Test
    void rejeitaTituloAcimaDoLimiteESeparacaoComControleInterno() {
        assertTrue(parser.titulo("Quais exemplares de " + "x".repeat(161)).isEmpty());
        assertTrue(parser.titulo("Quais exemplares de X" + " ".repeat(1400) + "\nY").isEmpty());
    }
}

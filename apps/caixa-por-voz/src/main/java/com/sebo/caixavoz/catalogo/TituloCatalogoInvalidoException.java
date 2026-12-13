package com.sebo.caixavoz.catalogo;

public class TituloCatalogoInvalidoException extends RuntimeException {
    public TituloCatalogoInvalidoException() {
        super("Informe um título não vazio com até 160 caracteres");
    }
}

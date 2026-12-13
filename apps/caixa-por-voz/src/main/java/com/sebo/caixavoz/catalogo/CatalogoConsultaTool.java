package com.sebo.caixavoz.catalogo;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.ai.tool.annotation.Tool;

/** Ferramenta de leitura limitada ao título extraído e validado pelo servidor. */
public class CatalogoConsultaTool {
    private final CatalogoLivros catalogo;
    private final String titulo;
    private final AtomicReference<List<LivroResumo>> resultado = new AtomicReference<>();

    public CatalogoConsultaTool(CatalogoLivros catalogo, String titulo) {
        this.catalogo = catalogo;
        this.titulo = titulo;
    }

    @Tool(description = "Consulta somente os exemplares do título autorizado nesta solicitação. Retorna apenas id, título, autor e estado; não informe preço, estoque, reserva ou pagamento.")
    public List<LivroResumo> consultarExemplares() {
        List<LivroResumo> livros = catalogo.buscarTodosPorTitulo(titulo);
        resultado.compareAndSet(null, livros);
        return livros;
    }

    public List<LivroResumo> resultado() {
        return resultado.get();
    }
}

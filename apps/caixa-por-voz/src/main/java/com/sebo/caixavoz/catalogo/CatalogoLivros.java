package com.sebo.caixavoz.catalogo;

import com.sebo.models.Livro;
import com.sebo.service.LivroService;
import java.util.List;
import org.springframework.stereotype.Service;

/** Adapta somente a consulta por título do serviço de acervo existente. */
@Service
public class CatalogoLivros {
    private final LivroService livroService;

    public CatalogoLivros(LivroService livroService) {
        this.livroService = livroService;
    }

    public List<LivroResumo> buscarTodosPorTitulo(String titulo) {
        if (titulo == null || titulo.trim().isEmpty() || titulo.length() > 160) {
            throw new TituloCatalogoInvalidoException();
        }
        try {
            return livroService.buscarTodosPorTitulo(titulo).stream()
                    .map(this::resumo)
                    .toList();
        } catch (Exception e) {
            throw new IllegalArgumentException("Não foi possível consultar o título informado", e);
        }
    }

    private LivroResumo resumo(Livro livro) {
        return new LivroResumo(livro.getId(), livro.getTitulo(), livro.getAutor(), livro.getEstado());
    }
}

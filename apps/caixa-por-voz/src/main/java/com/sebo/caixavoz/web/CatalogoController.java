package com.sebo.caixavoz.web;

import com.sebo.caixavoz.catalogo.CatalogoLivros;
import com.sebo.caixavoz.catalogo.LivroResumo;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/catalogo")
public class CatalogoController {
    private final CatalogoLivros catalogo;

    public CatalogoController(CatalogoLivros catalogo) {
        this.catalogo = catalogo;
    }

    @GetMapping
    public List<LivroResumo> buscar(@RequestParam String titulo) {
        return catalogo.buscarTodosPorTitulo(titulo);
    }
}

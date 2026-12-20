package com.sebo.service;

import com.sebo.models.Livro;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class LivroService {
    private final Map<Long, Livro> livros = new LinkedHashMap<>();
    private final Set<UUID> identidades = new HashSet<>();
    private FuncionarioService funcionarioService;
    private long proximoId = 1;

    public LivroService(FuncionarioService funcionarioService) {
        this.funcionarioService = funcionarioService;
    }

    public synchronized boolean adicionarLivro(Livro livro) throws Exception {
        if (livro == null) {
            throw new Exception("Livro não pode ser nulo");
        }

        if (livro.getId() != 0 || identidades.contains(livro.getIdentidadeCadastro())) {
            throw new IllegalArgumentException("Livro já identificado");
        }

        if (livro.getTitulo() == null || livro.getTitulo().trim().isEmpty()) {
            throw new Exception("Título é obrigatório");
        }

        if (livro.getCodigoFuncionario() == 0) {
            throw new Exception("Código do funcionário é obrigatório");
        }

        if (!funcionarioService.existeFuncionario(livro.getCodigoFuncionario())) {
            throw new Exception("Funcionário não encontrado");
        }

        long id = proximoId++;
        Livro registro = livro.copia();
        registro.setId(id);
        livros.put(id, registro);
        identidades.add(livro.getIdentidadeCadastro());
        livro.setId(id);
        return true;
    }

    public synchronized Livro buscarPorTitulo(String titulo) throws Exception {
        List<Livro> encontrados = buscarTodosPorTitulo(titulo);
        if (encontrados.size() > 1) {
            throw new IllegalStateException("Título ambíguo; use o ID do exemplar");
        }
        return encontrados.isEmpty() ? null : encontrados.get(0);
    }

    public synchronized List<Livro> buscarTodosPorTitulo(String titulo) throws Exception {
        if (titulo == null || titulo.trim().isEmpty()) {
            throw new Exception("Título não pode ser vazio");
        }
        List<Livro> encontrados = new ArrayList<>();
        for (Livro livro : livros.values()) {
            if (livro.getTitulo().equals(titulo)) {
                encontrados.add(livro.copia());
            }
        }
        return encontrados;
    }

    public synchronized boolean atualizarEstado(String titulo, String novoEstado) throws Exception {
        Livro livro = buscarPorTitulo(titulo);
        if (livro == null) {
            throw new Exception("Livro não encontrado");
        }
        return atualizarEstado(livro.getId(), novoEstado);
    }

    public synchronized boolean atualizarEstado(long id, String novoEstado) throws Exception {
        Livro registro = livros.get(id);
        if (registro == null) {
            throw new Exception("Livro não encontrado");
        }
        if (novoEstado == null || novoEstado.trim().isEmpty()) {
            throw new IllegalArgumentException("Estado é obrigatório");
        }
        registro.setEstado(novoEstado);
        return true;
    }

    public synchronized void atualizarPreco(long id, BigDecimal preco) {
        Livro registro = livros.get(id);
        if (registro == null) {
            throw new IllegalArgumentException("Livro não encontrado");
        }
        registro.setPreco(preco);
    }

    public synchronized Livro buscarPorId(long id) {
        Livro registro = livros.get(id);
        return registro == null ? null : registro.copia();
    }

    /** Snapshot do catálogo: alterações na lista ou nos livros não mudam o acervo. */
    public synchronized List<Livro> listarExemplares() {
        List<Livro> catalogo = new ArrayList<>();
        for (Livro livro : livros.values()) {
            catalogo.add(livro.copia());
        }
        return catalogo;
    }

    public synchronized int getTotalLivros() {
        return livros.size();
    }

    public synchronized void limpar() {
        livros.clear();
        identidades.clear();
    }
}

package com.sebo.service;

import com.sebo.models.Compra;
import com.sebo.models.Livro;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class CompraService {
    private final List<Compra> compras = new ArrayList<>();
    // Somente compras cadastradas ocupam o mapa; consultas devolvem cópias com o mesmo ID.
    private final Map<UUID, Compra> registros = new HashMap<>();
    private final Set<Long> exemplaresVendidos = new HashSet<>();
    private final Set<Long> exemplaresEmConfirmacao = new HashSet<>();
    private final ClienteService clienteService;
    private final LivroService livroService;

    public CompraService(ClienteService clienteService, LivroService livroService) {
        this.clienteService = clienteService;
        this.livroService = livroService;
    }

    public synchronized boolean adicionarCompra(Compra compra) throws Exception {
        if (compra == null) {
            throw new Exception("Compra não pode ser nula");
        }
        if (registros.containsKey(compra.getIdentidadeRegistro())) {
            throw new IllegalArgumentException("Compra já registrada");
        }

        // Verifica se cliente existe
        if (clienteService.buscarPorCPF(compra.getCpfCliente()) == null) {
            throw new Exception("Cliente não cadastrado");
        }

        if (compra.getIdLivro() < 0) {
            throw new IllegalArgumentException("ID do exemplar inválido");
        }
        Livro exemplar = compra.getIdLivro() > 0
                ? livroService.buscarPorId(compra.getIdLivro())
                : livroService.buscarPorTitulo(compra.getTituloLivro());
        if (exemplar == null) {
            throw new Exception("Livro não encontrado");
        }
        if (exemplaresVendidos.contains(exemplar.getId())) {
            throw new IllegalStateException("Exemplar já vendido");
        }
        if (compra.getTituloLivro() != null && !compra.getTituloLivro().equals(exemplar.getTitulo())) {
            throw new IllegalArgumentException("Título não corresponde ao exemplar");
        }

        if (compra.getQuantidade() != 1) {
            throw new IllegalArgumentException("Cada compra de exemplar deve ter quantidade 1");
        }
        BigDecimal precoDoExemplar = exemplar.getPreco();
        if (precoDoExemplar == null) {
            throw new IllegalStateException("Exemplar sem preço cadastrado");
        }
        String meio = normalizarMeio(compra.getFormaPagamento());
        if (meio.isEmpty()) {
            throw new IllegalArgumentException("Forma de pagamento é obrigatória");
        }

        Compra registro = compra.copia();
        registro.setCpfCliente(ValidadorCPF.normalizarCPF(compra.getCpfCliente()));
        registro.setIdLivro(exemplar.getId());
        registro.setTituloLivro(exemplar.getTitulo());
        registro.setValorTotalExato(precoDoExemplar);
        registro.setFormaPagamento(meio);
        registro.setStatus("PENDENTE");
        compra.setStatus("PENDENTE");
        compra.setFormaPagamento(meio);
        compra.setIdLivro(exemplar.getId());
        compra.setValorTotalExato(precoDoExemplar);
        compras.add(registro);
        registros.put(compra.getIdentidadeRegistro(), registro);
        return true;
    }

    public synchronized boolean confirmarPagamento(Compra compra, EstrategiaPagamento estrategia) {
        return "PAGA".equals(confirmarRegistro(compra, estrategia).getStatus());
    }

    /** Cópia do resultado desta tentativa, ainda sob o mesmo bloqueio da confirmação. */
    public synchronized Compra confirmarPagamentoComSnapshot(Compra compra, EstrategiaPagamento estrategia) {
        return confirmarRegistro(compra, estrategia).copia();
    }

    private Compra confirmarRegistro(Compra compra, EstrategiaPagamento estrategia) {
        UUID idCompra = compra == null ? null : compra.getIdentidadeRegistro();
        Compra registro = idCompra == null ? null : registros.get(idCompra);
        if (registro == null) {
            throw new IllegalArgumentException("Compra não registrada");
        }
        if (estrategia == null) {
            throw new IllegalArgumentException("Estratégia de pagamento é obrigatória");
        }
        if (!"PENDENTE".equals(registro.getStatus())) {
            throw new IllegalStateException("Compra não está pendente");
        }
        long idLivro = registro.getIdLivro();
        if (exemplaresVendidos.contains(idLivro)) {
            throw new IllegalStateException("Exemplar já vendido");
        }
        if (!exemplaresEmConfirmacao.add(idLivro)) {
            throw new IllegalStateException("Confirmação do exemplar já está em andamento");
        }
        try {
            String formaPagamento = normalizarMeio(estrategia.getFormaPagamento());
            if (!registroAtualEPendente(idCompra, registro)) {
                throw new IllegalStateException("Compra deixou de estar registrada e pendente durante a seleção da estratégia");
            }
            if (!normalizarMeio(registro.getFormaPagamento()).equalsIgnoreCase(formaPagamento)) {
                throw new IllegalArgumentException("Estratégia não corresponde à forma de pagamento");
            }
            boolean aprovado = estrategia.confirmar(registro.getValorTotalExato());
            if (!registroAtualEPendente(idCompra, registro)) {
                throw new IllegalStateException("Compra deixou de estar registrada e pendente durante a confirmação");
            }
            if (aprovado) {
                if (exemplaresVendidos.contains(idLivro)) {
                    throw new IllegalStateException("Exemplar já vendido");
                }
                registro.setStatus("PAGA");
                exemplaresVendidos.add(idLivro);
            }
            return registro;
        } finally {
            exemplaresEmConfirmacao.remove(idLivro);
        }
    }

    public synchronized void cancelarCompra(UUID idCompra) {
        Compra registro = registros.get(idCompra);
        if (registro == null) {
            throw new IllegalArgumentException("Compra não registrada");
        }
        if (!"PENDENTE".equals(registro.getStatus())) {
            throw new IllegalStateException("Compra não está pendente");
        }
        if (exemplaresEmConfirmacao.contains(registro.getIdLivro())) {
            throw new IllegalStateException("Exemplar em confirmação");
        }
        registro.setStatus("CANCELADA");
    }

    public synchronized boolean exemplarDisponivel(long idLivro) {
        Livro exemplar = livroService.buscarPorId(idLivro);
        return exemplar != null && exemplar.getPreco() != null
                && !exemplaresVendidos.contains(idLivro) && !exemplaresEmConfirmacao.contains(idLivro);
    }

    private boolean registroAtualEPendente(UUID idCompra, Compra registro) {
        return registros.get(idCompra) == registro && "PENDENTE".equals(registro.getStatus());
    }

    private static String normalizarMeio(String meio) {
        return meio == null ? "" : meio.trim();
    }

    public synchronized List<Compra> buscarCompraPorCPF(String cpf) throws Exception {
        if (cpf == null || cpf.isEmpty()) {
            throw new Exception("CPF não pode ser vazio");
        }

        String cpfNormalizado = ValidadorCPF.normalizarCPF(cpf);
        List<Compra> resultado = new ArrayList<>();

        for (Compra compra : compras) {
            if (ValidadorCPF.normalizarCPF(compra.getCpfCliente()).equals(cpfNormalizado)) {
                resultado.add(compra.copia());
            }
        }

        return resultado;
    }

    public synchronized Compra obterRelatorioCompra(String cpf, String tituloLivro) throws Exception {
        if (cpf == null || cpf.isEmpty()) {
            throw new Exception("CPF não pode ser vazio");
        }
        String cpfNormalizado = ValidadorCPF.normalizarCPF(cpf);
        Compra encontrado = null;
        for (Compra compra : compras) {
            if (ValidadorCPF.normalizarCPF(compra.getCpfCliente()).equals(cpfNormalizado)
                    && compra.getTituloLivro().equals(tituloLivro)) {
                if (encontrado != null) {
                    throw new IllegalStateException("Relatório ambíguo; use o ID da compra");
                }
                encontrado = compra;
            }
        }

        return encontrado == null ? null : encontrado.copia();
    }

    public synchronized Compra obterRelatorioCompra(UUID idCompra) {
        Compra registro = registros.get(idCompra);
        return registro == null ? null : registro.copia();
    }

    public synchronized int getTotalCompras() {
        return compras.size();
    }

    public synchronized void limpar() {
        compras.clear();
        registros.clear();
    }
}

package com.sebo.service;

import com.sebo.models.Compra;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class CompraService {
    private List<Compra> compras = new ArrayList<>();
    // Somente compras cadastradas ocupam o mapa; consultas devolvem cópias com o mesmo ID.
    private final Map<UUID, Compra> registros = new HashMap<>();
    private ClienteService clienteService;
    private LivroService livroService;

    public CompraService(ClienteService clienteService, LivroService livroService) {
        this.clienteService = clienteService;
        this.livroService = livroService;
    }

    public boolean adicionarCompra(Compra compra) throws Exception {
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

        // Verifica se livro existe
        if (livroService.buscarPorTitulo(compra.getTituloLivro()) == null) {
            throw new Exception("Livro não encontrado");
        }

        if (compra.getQuantidade() <= 0) {
            throw new IllegalArgumentException("Quantidade deve ser positiva");
        }
        if (!Double.isFinite(compra.getValorTotal())
                || BigDecimal.valueOf(compra.getValorTotal()).compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Valor total deve ser positivo e finito");
        }
        BigDecimal totalCentavos = BigDecimal.valueOf(compra.getValorTotal())
                .setScale(2, RoundingMode.HALF_UP);
        if (totalCentavos.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Valor total deve ser ao menos um centavo");
        }
        String meio = normalizarMeio(compra.getFormaPagamento());
        if (meio.isEmpty()) {
            throw new IllegalArgumentException("Forma de pagamento é obrigatória");
        }

        Compra registro = compra.copia();
        registro.setValorTotal(totalCentavos.doubleValue());
        registro.setFormaPagamento(meio);
        registro.setStatus("PENDENTE");
        compra.setStatus("PENDENTE");
        compra.setFormaPagamento(meio);
        compras.add(registro);
        registros.put(compra.getIdentidadeRegistro(), registro);
        return true;
    }

    public boolean confirmarPagamento(Compra compra, EstrategiaPagamento estrategia) {
        Compra registro = compra == null ? null : registros.get(compra.getIdentidadeRegistro());
        if (registro == null) {
            throw new IllegalArgumentException("Compra não registrada");
        }
        if (estrategia == null) {
            throw new IllegalArgumentException("Estratégia de pagamento é obrigatória");
        }
        if (!"PENDENTE".equals(registro.getStatus())) {
            throw new IllegalStateException("Compra não está pendente");
        }
        if (!normalizarMeio(registro.getFormaPagamento())
                .equalsIgnoreCase(normalizarMeio(estrategia.getFormaPagamento()))) {
            throw new IllegalArgumentException("Estratégia não corresponde à forma de pagamento");
        }
        boolean aprovado = estrategia.confirmar(BigDecimal.valueOf(registro.getValorTotal()));
        if (aprovado) {
            registro.setStatus("PAGA");
        }
        return aprovado;
    }

    private static String normalizarMeio(String meio) {
        return meio == null ? "" : meio.trim();
    }

    public List<Compra> buscarCompraPorCPF(String cpf) throws Exception {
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

    public Compra obterRelatorioCompra(String cpf, String tituloLivro) throws Exception {
        if (cpf == null || cpf.isEmpty()) {
            throw new Exception("CPF não pode ser vazio");
        }
        String cpfNormalizado = ValidadorCPF.normalizarCPF(cpf);
        for (Compra compra : compras) {
            if (ValidadorCPF.normalizarCPF(compra.getCpfCliente()).equals(cpfNormalizado)
                    && compra.getTituloLivro().equals(tituloLivro)) {
                return compra.copia();
            }
        }

        return null;
    }

    public int getTotalCompras() {
        return compras.size();
    }

    public void limpar() {
        compras.clear();
        registros.clear();
    }
}

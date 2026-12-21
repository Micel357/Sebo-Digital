package com.sebo.application;

import com.sebo.application.BalcaoService.ItemCatalogo;
import com.sebo.application.BalcaoService.MeioPagamento;
import com.sebo.application.BalcaoService.StatusVenda;
import com.sebo.application.BalcaoService.Venda;
import com.sebo.models.Cliente;
import com.sebo.models.Funcionario;
import com.sebo.models.Livro;
import com.sebo.service.ClienteService;
import com.sebo.service.CompraService;
import com.sebo.service.FuncionarioService;
import com.sebo.service.LivroService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BalcaoServiceTest {
    private static final String CPF = "529.982.247-25";
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-20T17:00:00Z"), ZoneOffset.UTC);
    private BalcaoService balcao;
    private LivroService livros;
    private Livro primeiro;
    private Livro segundo;
    private Livro semPreco;

    @BeforeEach
    void preparar() throws Exception {
        FuncionarioService funcionarios = new FuncionarioService();
        Funcionario atendente = new Funcionario("Caixa Demo", "11144477735", "Caixa");
        funcionarios.adicionarFuncionario(atendente);
        livros = new LivroService(funcionarios);
        primeiro = new Livro("Dom Casmurro", 1899, "Machado de Assis", "Bom", atendente.getCodigo(), new BigDecimal("35.00"));
        segundo = new Livro("Dom Casmurro", 1899, "Machado de Assis", "Regular", atendente.getCodigo(), new BigDecimal("19.90"));
        semPreco = new Livro("O Cortiço", 1890, "Aluísio Azevedo", "Bom", atendente.getCodigo());
        livros.adicionarLivro(primeiro);
        livros.adicionarLivro(segundo);
        livros.adicionarLivro(semPreco);
        ClienteService clientes = new ClienteService();
        clientes.cadastrarCliente(new Cliente("Cliente Demo", CPF, "cliente@example.test", null));
        balcao = new BalcaoService(livros, clientes, new CompraService(clientes, livros), RELOGIO);
    }

    @Test
    void buscaMostraExemplaresPrecoEDisponibilidade() {
        List<ItemCatalogo> catalogo = balcao.consultarCatalogo(" CASMURRO ");
        assertEquals(List.of(primeiro.getId(), segundo.getId()),
                catalogo.stream().map(ItemCatalogo::getId).collect(Collectors.toList()));
        assertEquals(new BigDecimal("35.00"), catalogo.get(0).getPreco());
        assertEquals(new BigDecimal("19.90"), catalogo.get(1).getPreco());
        assertTrue(catalogo.stream().allMatch(ItemCatalogo::isDisponivel));
        assertEquals(3, balcao.consultarCatalogo(" ").size());
        assertTrue(balcao.consultarCatalogo("ausente").isEmpty());
        ItemCatalogo semOferta = balcao.consultarCatalogo("cortiço").get(0);
        assertNull(semOferta.getPreco());
        assertFalse(semOferta.isDisponivel());
        assertThrows(UnsupportedOperationException.class, catalogo::clear);
    }

    @Test
    void vendaPixEmiteComprovanteExatoSemConsumirOutroExemplar() throws Exception {
        assertEquals("Cliente Demo", balcao.consultarNomeCliente(CPF));
        Venda pendente = balcao.registrarVenda(CPF, primeiro.getId(), MeioPagamento.PIX);
        assertEquals(StatusVenda.PENDENTE, pendente.getStatus());
        assertThrows(IllegalStateException.class, () -> balcao.consultarComprovante(pendente.getId()));

        assertEquals(StatusVenda.PAGA, balcao.confirmarPix(pendente.getId(), true).getStatus());
        livros.atualizarPreco(primeiro.getId(), new BigDecimal("40.00"));
        Venda comprovante = balcao.consultarComprovante(pendente.getId());
        assertEquals(pendente.getId(), comprovante.getId());
        assertEquals(primeiro.getId(), comprovante.getIdExemplar());
        assertEquals("Dom Casmurro", comprovante.getTitulo());
        assertEquals("Pix", comprovante.getMeio());
        assertEquals(new BigDecimal("35.00"), comprovante.getTotal());
        assertEquals(LocalDateTime.of(2026, 12, 20, 17, 0), comprovante.getDataHora());
        List<ItemCatalogo> resultado = balcao.consultarCatalogo("dom");
        assertFalse(resultado.get(0).isDisponivel());
        assertTrue(resultado.get(1).isDisponivel());
        assertThrows(IllegalStateException.class, () -> balcao.confirmarPix(pendente.getId(), true));
    }

    @Test
    void dinheiroInsuficientePermiteNovaTentativaSemBaixa() throws Exception {
        Venda venda = balcao.registrarVenda(CPF, segundo.getId(), MeioPagamento.DINHEIRO);
        assertEquals(StatusVenda.PENDENTE, balcao.confirmarDinheiro(venda.getId(), new BigDecimal("19.89")).getStatus());
        assertTrue(balcao.consultarCatalogo("dom").get(1).isDisponivel());
        assertEquals(StatusVenda.PAGA, balcao.confirmarDinheiro(venda.getId(), new BigDecimal("19.90")).getStatus());
        assertFalse(balcao.consultarCatalogo("dom").get(1).isDisponivel());
    }

    @Test
    void recusaECancelamentoNaoEmitemComprovanteNemBaixamEstoque() throws Exception {
        Venda venda = balcao.registrarVenda(CPF, primeiro.getId(), MeioPagamento.PIX);
        assertEquals(StatusVenda.PENDENTE, balcao.confirmarPix(venda.getId(), false).getStatus());
        assertEquals(StatusVenda.CANCELADA, balcao.cancelarVenda(venda.getId()).getStatus());
        assertTrue(balcao.consultarCatalogo("dom").get(0).isDisponivel());
        assertThrows(IllegalStateException.class, () -> balcao.consultarComprovante(venda.getId()));
        assertThrows(IllegalStateException.class, () -> balcao.confirmarPix(venda.getId(), true));
    }

    @Test
    void entradasInvalidasNaoConfirmamVendaNemMudamEstoque() throws Exception {
        assertThrows(NoSuchElementException.class, () -> balcao.consultarNomeCliente("12345678909"));
        assertThrows(IllegalArgumentException.class, () -> balcao.registrarVenda(CPF, 0, MeioPagamento.PIX));
        assertThrows(IllegalArgumentException.class, () -> balcao.registrarVenda(CPF, primeiro.getId(), null));
        assertThrows(IllegalStateException.class, () -> balcao.registrarVenda(CPF, semPreco.getId(), MeioPagamento.PIX));
        assertThrows(NoSuchElementException.class, () -> balcao.consultarVenda(new UUID(0, 1)));
        Venda venda = balcao.registrarVenda(CPF, primeiro.getId(), MeioPagamento.DINHEIRO);
        assertThrows(IllegalArgumentException.class, () -> balcao.confirmarPix(venda.getId(), true));
        assertThrows(IllegalArgumentException.class, () -> balcao.confirmarDinheiro(venda.getId(), new BigDecimal("35.001")));
        assertThrows(IllegalArgumentException.class, () -> balcao.confirmarDinheiro(venda.getId(), null));
        assertEquals(StatusVenda.PENDENTE, balcao.consultarVenda(venda.getId()).getStatus());
        assertTrue(balcao.consultarCatalogo("dom").get(0).isDisponivel());
    }

    @Test
    void snapshotDosLivrosNaoPermiteEditarAcervoPorFora() {
        List<Livro> copia = livros.listarExemplares();
        copia.get(0).setPreco(new BigDecimal("1.00"));
        copia.clear();
        assertEquals(new BigDecimal("35.00"), balcao.consultarCatalogo(null).get(0).getPreco());
        assertEquals(3, balcao.consultarCatalogo(null).size());
    }
    @Test
    void recusaPreservaResultadoMesmoSeOutraTentativaPagaAntesDaResposta() throws Exception {
        ClienteService clientes = new ClienteService();
        clientes.cadastrarCliente(new Cliente("Cliente Demo", CPF, "cliente@example.test", null));
        java.util.concurrent.CountDownLatch recusaDecidida = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch responderRecusa = new java.util.concurrent.CountDownLatch(1);
        CompraService compras = new CompraService(clientes, livros) {
            @Override
            public com.sebo.models.Compra confirmarPagamentoComSnapshot(
                    com.sebo.models.Compra compra, com.sebo.service.EstrategiaPagamento estrategia) {
                com.sebo.models.Compra resultado = super.confirmarPagamentoComSnapshot(compra, estrategia);
                if ("PENDENTE".equals(resultado.getStatus())) {
                    aguardarAprovacaoConcorrente();
                }
                return resultado;
            }

            @Override
            public boolean confirmarPagamento(
                    com.sebo.models.Compra compra, com.sebo.service.EstrategiaPagamento estrategia) {
                boolean aprovada = super.confirmarPagamento(compra, estrategia);
                if (!aprovada) {
                    aguardarAprovacaoConcorrente();
                }
                return aprovada;
            }

            private void aguardarAprovacaoConcorrente() {
                recusaDecidida.countDown();
                try {
                    assertTrue(responderRecusa.await(5, java.util.concurrent.TimeUnit.SECONDS));
                } catch (InterruptedException erro) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(erro);
                }
            }
        };
        BalcaoService concorrente = new BalcaoService(livros, clientes, compras, RELOGIO);
        UUID id = concorrente.registrarVenda(CPF, primeiro.getId(), MeioPagamento.PIX).getId();
        java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            java.util.concurrent.Future<Venda> recusada = executor.submit(() -> concorrente.confirmarPix(id, false));
            assertTrue(recusaDecidida.await(5, java.util.concurrent.TimeUnit.SECONDS));
            assertTrue(concorrente.consultarCatalogo("dom").get(0).isDisponivel());
            assertThrows(IllegalStateException.class, () -> concorrente.consultarComprovante(id));
            Venda aprovada = concorrente.confirmarPix(id, true);
            responderRecusa.countDown();

            assertEquals(StatusVenda.PENDENTE, recusada.get(5, java.util.concurrent.TimeUnit.SECONDS).getStatus());
            assertEquals(StatusVenda.PAGA, aprovada.getStatus());
            assertEquals(StatusVenda.PAGA, concorrente.consultarComprovante(id).getStatus());
            assertThrows(IllegalStateException.class, () -> concorrente.confirmarPix(id, true));
            assertFalse(concorrente.consultarCatalogo("dom").get(0).isDisponivel());
            assertTrue(concorrente.consultarCatalogo("dom").get(1).isDisponivel());
        } finally {
            responderRecusa.countDown();
            executor.shutdownNow();
        }
    }

}

package com.sebo.service;

import com.sebo.models.Cliente;
import com.sebo.models.Compra;
import com.sebo.models.Funcionario;
import com.sebo.models.Livro;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class IdentidadeAcervoTest {
    private FuncionarioService funcionarios;
    private LivroService livros;
    private CompraService compras;
    private Funcionario atendente;

    @BeforeEach
    void preparar() throws Exception {
        funcionarios = new FuncionarioService();
        livros = new LivroService(funcionarios);
        ClienteService clientes = new ClienteService();
        clientes.cadastrarCliente(new Cliente("Ana", "529.982.247-25", "ana@example.com", null));
        compras = new CompraService(clientes, livros);
        atendente = new Funcionario("Caio", "111.444.777-35", "Atendente");
        funcionarios.adicionarFuncionario(atendente);
    }

    private Livro exemplar(String estado) {
        return new Livro("O Cortiço", 1890, "Aluísio Azevedo", estado, atendente.getCodigo(), new BigDecimal("25.00"));
    }

    private Compra compra(Livro livro) {
        Compra compra = new Compra("529.982.247-25", "O Cortiço", 1, 25.00,
                "Pix", LocalDateTime.now(), "PAGA");
        compra.setIdLivro(livro.getId());
        return compra;
    }

    @Test
    void funcionarioRecebeCodigoRealEDadosExternosNaoMudamIndice() throws Exception {
        assertEquals(1, atendente.getCodigo());
        assertTrue(funcionarios.existeFuncionario(atendente.getCodigo()));
        assertFalse(funcionarios.existeFuncionario(9999));
        atendente.setCpf("00000000191");
        atendente.setCodigo(0);
        Funcionario consulta = funcionarios.buscarPorCPF("11144477735");
        consulta.setCodigo(9999);
        consulta.setCpf("00000000191");
        assertEquals(1, funcionarios.buscarPorCPF("11144477735").getCodigo());
        assertThrows(Exception.class, () -> funcionarios.adicionarFuncionario(
                new Funcionario("Duplicado", "11144477735", "Atendente")));
        assertThrows(IllegalArgumentException.class, () -> funcionarios.buscarPorCPF("111A44477735"));
        assertThrows(Exception.class, () -> funcionarios.adicionarFuncionario(atendente));
        Funcionario outro = new Funcionario("Outra", "00000000191", "Atendente");
        funcionarios.adicionarFuncionario(outro);
        assertEquals(2, outro.getCodigo());
        funcionarios.limpar();
        Funcionario novo = new Funcionario("Novo", "12345678909", "Atendente");
        funcionarios.adicionarFuncionario(novo);
        assertEquals(3, novo.getCodigo());
    }

    @Test
    void tituloIgualNaoSobrescreveExemplaresEAtualizacaoUsaId() throws Exception {
        Livro bom = exemplar("Bom");
        Livro gasto = exemplar("Gasto");
        livros.adicionarLivro(bom);
        livros.adicionarLivro(gasto);
        assertNotEquals(bom.getId(), gasto.getId());
        assertEquals(2, livros.getTotalLivros());
        assertEquals(2, livros.buscarTodosPorTitulo("O Cortiço").size());
        assertThrows(IllegalStateException.class, () -> livros.buscarPorTitulo("O Cortiço"));
        assertThrows(IllegalStateException.class, () -> livros.atualizarEstado("O Cortiço", "Novo"));
        livros.atualizarEstado(bom.getId(), "Ótimo");
        assertEquals("Ótimo", livros.buscarPorId(bom.getId()).getEstado());
        assertEquals("Gasto", livros.buscarPorId(gasto.getId()).getEstado());
        bom.setTitulo("Outro");
        bom.setCodigoFuncionario(9999);
        Livro consulta = livros.buscarPorId(gasto.getId());
        consulta.setTitulo("Outro");
        assertEquals(2, livros.buscarTodosPorTitulo("O Cortiço").size());
        assertThrows(IllegalArgumentException.class, () -> livros.adicionarLivro(bom));
    }

    @Test
    void vinculoExigeFuncionarioCadastradoENaoReutilizaId() throws Exception {
        assertThrows(Exception.class, () -> livros.adicionarLivro(new Livro("Livro", 2020, "Autor", "Bom", 9999)));
        assertThrows(Exception.class, () -> livros.adicionarLivro(new Livro(" ", 2020, "Autor", "Bom", atendente.getCodigo())));
        Livro primeiro = exemplar("Bom");
        livros.adicionarLivro(primeiro);
        livros.limpar();
        Livro segundo = exemplar("Regular");
        livros.adicionarLivro(segundo);
        assertTrue(segundo.getId() > primeiro.getId());
        assertNull(livros.buscarPorId(primeiro.getId()));
    }

    @Test
    void compraUsaExemplarEIdDaCompraDesambiguaRelatorio() throws Exception {
        Livro bom = exemplar("Bom");
        Livro gasto = exemplar("Gasto");
        livros.adicionarLivro(bom);
        livros.adicionarLivro(gasto);
        assertThrows(IllegalStateException.class, () -> compras.adicionarCompra(
                new Compra("52998224725", "O Cortiço", 1, 25.00, "Pix", LocalDateTime.now(), null)));
        Compra primeira = compra(bom);
        Compra segunda = compra(gasto);
        compras.adicionarCompra(primeira);
        compras.adicionarCompra(segunda);
        assertEquals(bom.getId(), compras.obterRelatorioCompra(primeira.getIdentidadeRegistro()).getIdLivro());
        assertEquals(gasto.getId(), compras.obterRelatorioCompra(segunda.getIdentidadeRegistro()).getIdLivro());
        assertThrows(IllegalStateException.class, () -> compras.obterRelatorioCompra("52998224725", "O Cortiço"));
        assertEquals(2, compras.buscarCompraPorCPF("529.982.247-25").size());
        assertThrows(IllegalArgumentException.class,
                () -> compras.buscarCompraPorCPF("529A98224725"));
        assertThrows(IllegalArgumentException.class,
                () -> compras.obterRelatorioCompra("529A98224725", "O Cortiço"));
        livros.limpar();
        assertEquals("O Cortiço", compras.obterRelatorioCompra(primeira.getIdentidadeRegistro()).getTituloLivro());
        assertEquals(bom.getId(), compras.obterRelatorioCompra(primeira.getIdentidadeRegistro()).getIdLivro());
    }

    @Test
    void exemplarNaoRepresentaVariasUnidadesEEntradaNulaFalha() throws Exception {
        Livro livro = exemplar("Bom");
        livros.adicionarLivro(livro);
        Compra duas = compra(livro);
        duas.setQuantidade(2);
        assertThrows(IllegalArgumentException.class, () -> compras.adicionarCompra(duas));
        Compra idInvalido = compra(livro);
        idInvalido.setIdLivro(-1);
        assertThrows(IllegalArgumentException.class, () -> compras.adicionarCompra(idInvalido));
        assertThrows(Exception.class, () -> livros.adicionarLivro(null));
        assertThrows(Exception.class, () -> funcionarios.adicionarFuncionario(null));
        assertEquals(0, compras.getTotalCompras());
    }

    @Test
    void exemplarVendidoNaoPodeSerPagoDeNovoMasRecusaNaoOConsome() throws Exception {
        Livro primeiro = exemplar("Bom");
        Livro segundo = exemplar("Regular");
        livros.adicionarLivro(primeiro);
        livros.adicionarLivro(segundo);
        Compra tentativa = compra(primeiro);
        Compra concorrente = compra(primeiro);
        Compra outroExemplar = compra(segundo);
        compras.adicionarCompra(tentativa);
        compras.adicionarCompra(concorrente);
        compras.adicionarCompra(outroExemplar);
        assertFalse(compras.confirmarPagamento(tentativa, new PixSimulado(false)));
        assertTrue(compras.confirmarPagamento(concorrente, new PixSimulado(true)));
        AtomicInteger chamadas = new AtomicInteger();
        EstrategiaPagamento estrategia = new EstrategiaPagamento() {
            public String getFormaPagamento() { return "Pix"; }
            public boolean confirmar(BigDecimal total) { chamadas.incrementAndGet(); return true; }
        };
        assertThrows(IllegalStateException.class, () -> compras.confirmarPagamento(tentativa, estrategia));
        assertEquals(0, chamadas.get());
        assertEquals("PENDENTE", compras.obterRelatorioCompra(tentativa.getIdentidadeRegistro()).getStatus());
        assertTrue(compras.confirmarPagamento(outroExemplar, estrategia));
        assertEquals(1, chamadas.get());
        assertThrows(IllegalStateException.class, () -> compras.adicionarCompra(compra(primeiro)));
        compras.limpar();
        assertThrows(IllegalStateException.class, () -> compras.adicionarCompra(compra(primeiro)));
    }

    @Test
    void falhaDaEstrategiaPermiteNovaTentativa() throws Exception {
        Livro livro = exemplar("Bom");
        livros.adicionarLivro(livro);
        Compra compra = compra(livro);
        compras.adicionarCompra(compra);
        EstrategiaPagamento falha = new EstrategiaPagamento() {
            public String getFormaPagamento() { return "Pix"; }
            public boolean confirmar(BigDecimal total) { throw new IllegalStateException("simulação falhou"); }
        };
        assertThrows(IllegalStateException.class, () -> compras.confirmarPagamento(compra, falha));
        assertEquals("PENDENTE", compras.obterRelatorioCompra(compra.getIdentidadeRegistro()).getStatus());
        assertTrue(compras.confirmarPagamento(compra, new PixSimulado(true)));
    }

    @Test
    void confirmacoesSimultaneasVendamUmaUnicaVez() throws Exception {
        Livro livro = exemplar("Bom");
        livros.adicionarLivro(livro);
        Compra uma = compra(livro);
        Compra outra = compra(livro);
        compras.adicionarCompra(uma);
        compras.adicionarCompra(outra);
        AtomicInteger chamadas = new AtomicInteger();
        EstrategiaPagamento estrategia = new EstrategiaPagamento() {
            public String getFormaPagamento() { return "Pix"; }
            public boolean confirmar(BigDecimal total) { chamadas.incrementAndGet(); return true; }
        };
        CountDownLatch inicio = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> a = executor.submit(() -> { inicio.await(); return tentarPagar(uma, estrategia); });
            Future<Boolean> b = executor.submit(() -> { inicio.await(); return tentarPagar(outra, estrategia); });
            inicio.countDown();
            assertNotEquals(a.get(5, TimeUnit.SECONDS), b.get(5, TimeUnit.SECONDS));
            assertEquals(1, chamadas.get());
            long pagas = compras.buscarCompraPorCPF("52998224725").stream()
                    .filter(compra -> "PAGA".equals(compra.getStatus())).count();
            assertEquals(1, pagas);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void estrategiaQueLimpaDuranteCallbackNaoAprovaRegistroFantasmaNemBloqueiaExemplar() throws Exception {
        Livro livro = exemplar("Bom");
        livros.adicionarLivro(livro);
        Compra compra = compra(livro);
        compras.adicionarCompra(compra);
        EstrategiaPagamento limpaEAprova = new EstrategiaPagamento() {
            public String getFormaPagamento() { return "Pix"; }
            public boolean confirmar(BigDecimal total) {
                compras.limpar();
                return true;
            }
        };
        assertThrows(IllegalStateException.class,
                () -> compras.confirmarPagamento(compra, limpaEAprova));
        assertEquals(0, compras.getTotalCompras());

        Compra novaCompra = compra(livro);
        compras.adicionarCompra(novaCompra);
        assertTrue(compras.confirmarPagamento(novaCompra, new PixSimulado(true)));
        assertEquals("PAGA", compras.obterRelatorioCompra(novaCompra.getIdentidadeRegistro()).getStatus());
    }

    @Test
    void getterECallbackDaStrategyBloqueiamReentradaAntesDeOutroCallback() throws Exception {
        Livro livro = exemplar("Bom");
        livros.adicionarLivro(livro);
        Compra atual = compra(livro);
        Compra outra = compra(livro);
        compras.adicionarCompra(atual);
        compras.adicionarCompra(outra);
        AtomicInteger chamadasAninhadas = new AtomicInteger();
        EstrategiaPagamento estrategiaAninhada = new EstrategiaPagamento() {
            public String getFormaPagamento() { chamadasAninhadas.incrementAndGet(); return "Pix"; }
            public boolean confirmar(BigDecimal total) { chamadasAninhadas.incrementAndGet(); return true; }
        };
        EstrategiaPagamento strategyReentrante = new EstrategiaPagamento() {
            public String getFormaPagamento() {
                assertThrows(IllegalStateException.class,
                        () -> compras.confirmarPagamento(atual, estrategiaAninhada));
                assertThrows(IllegalStateException.class,
                        () -> compras.confirmarPagamento(outra, estrategiaAninhada));
                return "Pix";
            }

            public boolean confirmar(BigDecimal total) {
                assertThrows(IllegalStateException.class,
                        () -> compras.confirmarPagamento(atual, estrategiaAninhada));
                assertThrows(IllegalStateException.class,
                        () -> compras.confirmarPagamento(outra, estrategiaAninhada));
                return true;
            }
        };

        assertTrue(compras.confirmarPagamento(atual, strategyReentrante));
        assertEquals(0, chamadasAninhadas.get());
        assertEquals("PAGA", compras.obterRelatorioCompra(atual.getIdentidadeRegistro()).getStatus());
        assertEquals("PENDENTE", compras.obterRelatorioCompra(outra.getIdentidadeRegistro()).getStatus());
    }

    @Test
    void falhaAoObterMeioLiberaReservaParaNovaTentativa() throws Exception {
        Livro livro = exemplar("Bom");
        livros.adicionarLivro(livro);
        Compra compra = compra(livro);
        compras.adicionarCompra(compra);
        EstrategiaPagamento getterFalha = new EstrategiaPagamento() {
            public String getFormaPagamento() { throw new IllegalStateException("getter falhou"); }
            public boolean confirmar(BigDecimal total) { fail("callback não deve ser chamado"); return true; }
        };
        assertThrows(IllegalStateException.class,
                () -> compras.confirmarPagamento(compra, getterFalha));
        assertTrue(compras.confirmarPagamento(compra, new PixSimulado(true)));
    }

    private boolean tentarPagar(Compra compra, EstrategiaPagamento estrategia) {
        try {
            return compras.confirmarPagamento(compra, estrategia);
        } catch (IllegalStateException vendido) {
            return false;
        }
    }
}

package com.sebo.service;

import com.sebo.models.Cliente;
import com.sebo.models.Compra;
import com.sebo.models.Funcionario;
import com.sebo.models.Livro;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AcervoContractRegressionTest {
    private ClienteService clientes;
    private FuncionarioService funcionarios;
    private LivroService livros;
    private CompraService compras;

    @BeforeEach
    void setUp() throws Exception {
        clientes = new ClienteService();
        clientes.cadastrarCliente(new Cliente("Ana", "52998224725", "ana@example.test", null));
        funcionarios = new FuncionarioService();
        funcionarios.adicionarFuncionario(new Funcionario("Caio", "11144477735", "Atendente"));
        livros = new LivroService(funcionarios);
        compras = new CompraService(clientes, livros);
    }

    @Test
    void confirmacoesConcorrentesDeExemplaresIguaisPorTituloSaoIndependentes() throws Exception {
        Livro primeiro = adicionarExemplar("O Cortiço", "Bom");
        Livro segundo = adicionarExemplar("O Cortiço", "Regular");
        Compra compraUm = criarCompra(primeiro);
        Compra compraDois = criarCompra(segundo);
        compras.adicionarCompra(compraUm);
        compras.adicionarCompra(compraDois);

        AtomicInteger chamadasPrimeiro = new AtomicInteger();
        AtomicInteger chamadasSegundo = new AtomicInteger();
        EstrategiaPagamento pixPrimeiro = estrategiaQueAprova(chamadasPrimeiro);
        EstrategiaPagamento pixSegundo = estrategiaQueAprova(chamadasSegundo);
        CountDownLatch prontos = new CountDownLatch(2);
        CountDownLatch iniciar = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<Boolean> primeiroPago = executor.submit(() -> {
                prontos.countDown();
                if (!iniciar.await(3, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("A barreira de início expirou");
                }
                return compras.confirmarPagamento(compraUm, pixPrimeiro);
            });
            Future<Boolean> segundoPago = executor.submit(() -> {
                prontos.countDown();
                if (!iniciar.await(3, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("A barreira de início expirou");
                }
                return compras.confirmarPagamento(compraDois, pixSegundo);
            });

            assertTrue(prontos.await(3, TimeUnit.SECONDS), "As duas confirmações devem estar prontas");
            iniciar.countDown();
            assertTrue(primeiroPago.get(5, TimeUnit.SECONDS));
            assertTrue(segundoPago.get(5, TimeUnit.SECONDS));
        } finally {
            iniciar.countDown();
            executor.shutdownNow();
        }

        assertEquals(1, chamadasPrimeiro.get());
        assertEquals(1, chamadasSegundo.get());
        assertEquals("PAGA", compras.obterRelatorioCompra(compraUm.getIdentidadeRegistro()).getStatus());
        assertEquals("PAGA", compras.obterRelatorioCompra(compraDois.getIdentidadeRegistro()).getStatus());
        assertEquals(primeiro.getId(), compras.obterRelatorioCompra(compraUm.getIdentidadeRegistro()).getIdLivro());
        assertEquals(segundo.getId(), compras.obterRelatorioCompra(compraDois.getIdentidadeRegistro()).getIdLivro());
    }

    @Test
    void atualizarLivroComIdInexistenteNaoAlteraOAcervo() throws Exception {
        Livro primeiro = adicionarExemplar("O Cortiço", "Bom");
        Livro segundo = adicionarExemplar("Macunaíma", "Regular");

        assertThrows(Exception.class, () -> livros.atualizarEstado(9999L, "Novo"));

        assertEquals(2, livros.getTotalLivros());
        assertEquals("Bom", livros.buscarPorId(primeiro.getId()).getEstado());
        assertEquals("Regular", livros.buscarPorId(segundo.getId()).getEstado());
    }

    @Test
    void rejeitarEstadoEmBrancoPreservaEstadoDoExemplar() throws Exception {
        Livro exemplar = adicionarExemplar("O Cortiço", "Bom");

        assertThrows(IllegalArgumentException.class,
                () -> livros.atualizarEstado(exemplar.getId(), "   "));

        assertEquals("Bom", livros.buscarPorId(exemplar.getId()).getEstado());
    }

    @Test
    void compraComTituloDivergenteDoIdNaoRegistraNemConsomeExemplar() throws Exception {
        Livro exemplar = adicionarExemplar("O Cortiço", "Bom");
        adicionarExemplar("Dom Casmurro", "Regular");
        Compra divergente = new Compra("52998224725", "Dom Casmurro", 1, 25.00,
                "Pix", LocalDateTime.now(), "PENDENTE");
        divergente.setIdLivro(exemplar.getId());

        assertThrows(IllegalArgumentException.class, () -> compras.adicionarCompra(divergente));
        assertEquals(0, compras.getTotalCompras());

        Compra correta = criarCompra(exemplar);
        assertTrue(compras.adicionarCompra(correta));
        assertEquals(1, compras.getTotalCompras());
    }

    @Test
    void buscaPorTituloSemCorrespondenciaRetornaListaVaziaSemMudarOAcervo() throws Exception {
        adicionarExemplar("O Cortiço", "Bom");
        adicionarExemplar("Macunaíma", "Regular");

        assertTrue(livros.buscarTodosPorTitulo("Título ausente").isEmpty());
        assertEquals(2, livros.getTotalLivros());
    }

    private Livro adicionarExemplar(String titulo, String estado) throws Exception {
        Livro livro = new Livro(titulo, 2020, "Autor Fictício", estado, 1, new BigDecimal("25.00"));
        livros.adicionarLivro(livro);
        return livro;
    }

    private Compra criarCompra(Livro livro) {
        Compra compra = new Compra("52998224725", livro.getTitulo(), 1, 25.00,
                "Pix", LocalDateTime.now(), "PENDENTE");
        compra.setIdLivro(livro.getId());
        return compra;
    }

    private EstrategiaPagamento estrategiaQueAprova(AtomicInteger chamadas) {
        return new EstrategiaPagamento() {
            @Override
            public String getFormaPagamento() {
                return "Pix";
            }

            @Override
            public boolean confirmar(BigDecimal total) {
                chamadas.incrementAndGet();
                return total.compareTo(new BigDecimal("25.00")) == 0;
            }
        };
    }
}

package com.sebo.service;

import com.sebo.models.Cliente;
import com.sebo.models.Compra;
import com.sebo.models.Funcionario;
import com.sebo.models.Livro;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BalcaoVendaPrecoTest {
    private static final String CPF = "52998224725";
    private static final LocalDateTime DATA = LocalDateTime.of(2026, 12, 20, 13, 0);
    private LivroService livros;
    private CompraService compras;
    private int atendente;

    @BeforeEach
    void preparar() throws Exception {
        ClienteService clientes = new ClienteService();
        clientes.cadastrarCliente(new Cliente("Cliente Demo", CPF, "cliente@example.test", null));
        FuncionarioService funcionarios = new FuncionarioService();
        Funcionario funcionario = new Funcionario("Pessoa Demo", "11144477735", "Caixa");
        funcionarios.adicionarFuncionario(funcionario);
        atendente = funcionario.getCodigo();
        livros = new LivroService(funcionarios);
        compras = new CompraService(clientes, livros);
    }

    private Livro exemplar(String preco) throws Exception {
        Livro livro = new Livro("Dom Casmurro", 1899, "Machado de Assis", "Bom", atendente);
        if (preco != null) livro.setPreco(new BigDecimal(preco));
        livros.adicionarLivro(livro);
        return livro;
    }

    @Test
    void totalExatoEComprovanteSobreviveAReajuste() throws Exception {
        Livro livro = exemplar("35");
        Compra venda = new Compra(CPF, livro.getId(), "Dinheiro", DATA);
        assertNull(venda.getValorTotalExato());
        assertTrue(compras.adicionarCompra(venda));
        assertFalse(compras.confirmarPagamento(venda, new DinheiroSimulado(new BigDecimal("34.99"))));
        assertTrue(compras.confirmarPagamento(venda, new DinheiroSimulado(new BigDecimal("35.00"))));
        livros.atualizarPreco(livro.getId(), new BigDecimal("40.00"));
        Compra comprovante = compras.obterRelatorioCompra(venda.getIdentidadeRegistro());
        assertEquals(new BigDecimal("35.00"), comprovante.getValorTotalExato());
        assertEquals(DATA, comprovante.getDataHora());
        assertEquals(livro.getId(), comprovante.getIdLivro());
        assertEquals("PAGA", comprovante.getStatus());
        assertFalse(compras.exemplarDisponivel(livro.getId()));
    }

    @Test
    void semPrecoNaoVendeEPrecoInvalidoNaoSobrescreveCadastro() throws Exception {
        Livro livro = exemplar(null);
        assertFalse(compras.exemplarDisponivel(livro.getId()));
        Compra venda = new Compra(CPF, livro.getId(), "Pix", DATA);
        assertThrows(IllegalStateException.class, () -> compras.adicionarCompra(venda));
        assertEquals(0, compras.getTotalCompras());
        livros.atualizarPreco(livro.getId(), new BigDecimal("0.01"));
        for (String invalido : new String[]{"0", "-1.00", "0.001", "2.555"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> livros.atualizarPreco(livro.getId(), new BigDecimal(invalido)));
        }
        assertThrows(IllegalArgumentException.class, () -> livros.atualizarPreco(livro.getId(), null));
        assertEquals(new BigDecimal("0.01"), livros.buscarPorId(livro.getId()).getPreco());
        assertTrue(compras.adicionarCompra(venda));
    }

    @Test
    void recusaOuCancelamentoNaoDerrubamEstoqueNemPermitemPagarVendaCancelada() throws Exception {
        Livro livro = exemplar("35.00");
        Compra primeira = new Compra(CPF, livro.getId(), "Pix", DATA);
        compras.adicionarCompra(primeira);
        assertFalse(compras.confirmarPagamento(primeira, new PixSimulado(false)));
        assertTrue(compras.exemplarDisponivel(livro.getId()));
        compras.cancelarCompra(primeira.getIdentidadeRegistro());
        assertEquals("CANCELADA", compras.obterRelatorioCompra(primeira.getIdentidadeRegistro()).getStatus());
        assertThrows(IllegalStateException.class,
                () -> compras.confirmarPagamento(primeira, new PixSimulado(true)));
        assertTrue(compras.exemplarDisponivel(livro.getId()));

        Compra segunda = new Compra(CPF, livro.getId(), "Pix", DATA);
        compras.adicionarCompra(segunda);
        assertTrue(compras.confirmarPagamento(segunda, new PixSimulado(true)));
        assertThrows(IllegalStateException.class, () -> compras.cancelarCompra(segunda.getIdentidadeRegistro()));
    }

    @Test
    void exemplaresDoMesmoTituloConservamPrecosDistintosECopiasIsoladas() throws Exception {
        Livro primeiro = exemplar("19.90");
        Livro segundo = exemplar("27.00");
        primeiro.setPreco(new BigDecimal("1.00"));
        livros.buscarPorId(segundo.getId()).setPreco(new BigDecimal("2.00"));
        Compra venda1 = new Compra(CPF, primeiro.getId(), "Pix", DATA);
        Compra venda2 = new Compra(CPF, segundo.getId(), "Pix", DATA);
        assertTrue(compras.adicionarCompra(venda1));
        assertTrue(compras.adicionarCompra(venda2));
        assertEquals(new BigDecimal("19.90"), venda1.getValorTotalExato());
        assertEquals(new BigDecimal("27.00"), venda2.getValorTotalExato());
    }
}

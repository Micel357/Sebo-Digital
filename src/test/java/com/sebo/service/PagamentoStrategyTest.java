package com.sebo.service;

import com.sebo.models.Cliente;
import com.sebo.models.Compra;
import com.sebo.models.Funcionario;
import com.sebo.models.Livro;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PagamentoStrategyTest {
    private CompraService servico;
    private LivroService livros;

    @BeforeEach
    void preparar() throws Exception {
        ClienteService clientes = new ClienteService();
        FuncionarioService funcionarios = new FuncionarioService();
        livros = new LivroService(funcionarios);
        clientes.cadastrarCliente(new Cliente("Ana Souza", "52998224725", "ana@example.com", null));
        funcionarios.adicionarFuncionario(new Funcionario("Caio Lima", "11144477735", "Atendente"));
        livros.adicionarLivro(new Livro("O Cortiço", 1890, "Aluísio Azevedo", "Bom", 1));
        servico = new CompraService(clientes, livros);
    }

    private Compra compra(String meio) {
        return new Compra("52998224725", "O Cortiço", 1, 25.00, meio, LocalDateTime.now(), "PAGA");
    }

    private Compra compraDeOutroExemplar(String meio) throws Exception {
        Livro outro = new Livro("O Cortiço", 1890, "Aluísio Azevedo", "Regular", 1);
        livros.adicionarLivro(outro);
        Compra compra = compra(meio);
        compra.setIdLivro(outro.getId());
        return compra;
    }

    @Test
    void pixRecusadoPermanecePendenteEPodeSerAprovadoDepois() throws Exception {
        Compra compra = compra("Pix");
        servico.adicionarCompra(compra);
        assertEquals("PENDENTE", compra.getStatus());
        assertFalse(servico.confirmarPagamento(compra, new PixSimulado(false)));
        assertEquals("PENDENTE", compra.getStatus());
        assertTrue(servico.confirmarPagamento(compra, new PixSimulado(true)));
        assertEquals("PAGA", servico.buscarCompraPorCPF("52998224725").get(0).getStatus());
        assertThrows(IllegalStateException.class,
                () -> servico.confirmarPagamento(compra, new PixSimulado(true)));
    }

    @Test
    void dinheiroExigeValorSuficiente() throws Exception {
        Compra compra = compra("Dinheiro");
        servico.adicionarCompra(compra);
        assertFalse(servico.confirmarPagamento(compra, new DinheiroSimulado(new BigDecimal("24.99"))));
        assertEquals("PENDENTE", compra.getStatus());
        assertTrue(servico.confirmarPagamento(compra, new DinheiroSimulado(new BigDecimal("25.00"))));
        assertEquals("PAGA", servico.buscarCompraPorCPF("52998224725").get(0).getStatus());
    }

    @Test
    void estrategiaNovaFuncionaSemAlterarServico() throws Exception {
        Compra compra = compra("Vale fictício");
        servico.adicionarCompra(compra);
        EstrategiaPagamento vale = new EstrategiaPagamento() {
            public String getFormaPagamento() { return "Vale fictício"; }
            public boolean confirmar(BigDecimal total) {
                return total.compareTo(new BigDecimal("25.00")) == 0;
            }
        };
        assertTrue(servico.confirmarPagamento(compra, vale));
        assertEquals("PAGA", servico.buscarCompraPorCPF("52998224725").get(0).getStatus());
    }

    @Test
    void cadastroRejeitaEntradasInvalidasSemArmazenar() {
        Compra quantidade = compra("Pix");
        quantidade.setQuantidade(0);
        Compra valor = compra("Pix");
        valor.setValorTotal(Double.NaN);
        Compra infinito = compra("Pix");
        infinito.setValorTotal(Double.POSITIVE_INFINITY);
        Compra zero = compra("Pix");
        zero.setValorTotal(0);
        Compra negativo = compra("Pix");
        negativo.setValorTotal(-1);
        Compra meio = compra(" ");
        Compra meioNulo = compra(null);
        assertThrows(IllegalArgumentException.class, () -> servico.adicionarCompra(quantidade));
        assertThrows(IllegalArgumentException.class, () -> servico.adicionarCompra(valor));
        assertThrows(IllegalArgumentException.class, () -> servico.adicionarCompra(infinito));
        assertThrows(IllegalArgumentException.class, () -> servico.adicionarCompra(zero));
        assertThrows(IllegalArgumentException.class, () -> servico.adicionarCompra(negativo));
        assertThrows(IllegalArgumentException.class, () -> servico.adicionarCompra(meio));
        assertThrows(IllegalArgumentException.class, () -> servico.adicionarCompra(meioNulo));
        assertEquals(0, servico.getTotalCompras());
    }

    @Test
    void confirmacaoRejeitaCompraNaoRegistradaEstrategiaErradaOuNula() throws Exception {
        Compra compra = compra("Pix");
        assertThrows(IllegalArgumentException.class,
                () -> servico.confirmarPagamento(compra, new PixSimulado(true)));
        servico.adicionarCompra(compra);
        assertThrows(IllegalArgumentException.class,
                () -> servico.confirmarPagamento(compra, new DinheiroSimulado(new BigDecimal("25"))));
        assertThrows(IllegalArgumentException.class,
                () -> servico.confirmarPagamento(compra, null));
        assertEquals("PENDENTE", compra.getStatus());
    }

    @Test
    void mesmaInstanciaNaoPodeSerCadastradaDuasVezes() throws Exception {
        Compra compra = compra("Pix");
        servico.adicionarCompra(compra);
        assertTrue(servico.confirmarPagamento(compra, new PixSimulado(true)));
        assertThrows(IllegalArgumentException.class, () -> servico.adicionarCompra(compra));
        assertEquals(1, servico.getTotalCompras());
        assertEquals("PAGA", servico.buscarCompraPorCPF("52998224725").get(0).getStatus());
    }

    @Test
    void duasComprasDistintasDoMesmoLivroSaoRegistradas() throws Exception {
        Compra primeira = compra("Pix");
        Compra segunda = compra("Pix");
        servico.adicionarCompra(primeira);
        servico.adicionarCompra(segunda);
        assertEquals(2, servico.getTotalCompras());
    }

    @Test
    void mudancasNasReferenciasExternasNaoAlteramRegistroNemTotalConfirmado() throws Exception {
        Compra original = compra("Dinheiro");
        servico.adicionarCompra(original);
        Compra consulta = servico.buscarCompraPorCPF("52998224725").get(0);
        original.setStatus("PAGA");
        original.setValorTotal(1.0);
        original.setCpfCliente("outro");
        original.setTituloLivro("outro");
        original.setQuantidade(99);
        original.setFormaPagamento("Pix");
        consulta.setStatus("PAGA");
        consulta.setValorTotal(1.0);
        consulta.setCpfCliente("outro");
        consulta.setTituloLivro("outro");
        consulta.setQuantidade(99);
        consulta.setFormaPagamento("Pix");

        Compra registro = servico.obterRelatorioCompra("52998224725", "O Cortiço");
        assertEquals("PENDENTE", registro.getStatus());
        assertEquals(25.0, registro.getValorTotal());
        assertEquals(1, registro.getQuantidade());
        assertEquals("Dinheiro", registro.getFormaPagamento());
        assertFalse(servico.confirmarPagamento(consulta, new DinheiroSimulado(new BigDecimal("1.00"))));
        assertFalse(servico.confirmarPagamento(original, new DinheiroSimulado(new BigDecimal("1.00"))));
        assertTrue(servico.confirmarPagamento(registro, new DinheiroSimulado(new BigDecimal("25.00"))));
        assertEquals("PAGA", servico.buscarCompraPorCPF("52998224725").get(0).getStatus());
    }

    @Test
    void meioAceitaEspacosECaixaMasNaoEstrategiaDivergente() throws Exception {
        Compra compra = compra(" Pix ");
        servico.adicionarCompra(compra);
        assertEquals("Pix", servico.buscarCompraPorCPF("52998224725").get(0).getFormaPagamento());
        assertThrows(IllegalArgumentException.class,
                () -> servico.confirmarPagamento(compra, new DinheiroSimulado(new BigDecimal("25"))));
        assertTrue(servico.confirmarPagamento(compra, new PixSimulado(true)));

        Compra outra = compraDeOutroExemplar("pIX");
        servico.adicionarCompra(outra);
        assertTrue(servico.confirmarPagamento(outra, new PixSimulado(true)));
    }

    @Test
    void meioHistoricoSemEstrategiaPermanecePendente() throws Exception {
        Compra compra = compra("Cartão de Crédito");
        servico.adicionarCompra(compra);
        assertThrows(IllegalArgumentException.class,
                () -> servico.confirmarPagamento(compra, new PixSimulado(true)));
        assertEquals("PENDENTE", servico.buscarCompraPorCPF("52998224725").get(0).getStatus());
    }

    @Test
    void muitasConsultasNaoRetemCopiasEConsultaPodeConfirmar() throws Exception {
        Compra original = compra("Pix");
        servico.adicionarCompra(original);
        Field campo = CompraService.class.getDeclaredField("registros");
        campo.setAccessible(true);
        Map<?, ?> registros = (Map<?, ?>) campo.get(servico);
        assertEquals(1, registros.size());

        Compra consulta = servico.obterRelatorioCompra("52998224725", "O Cortiço");
        for (int i = 0; i < 1000; i++) {
            servico.buscarCompraPorCPF("52998224725");
            servico.obterRelatorioCompra("52998224725", "O Cortiço");
        }
        assertEquals(1, registros.size());
        assertTrue(servico.confirmarPagamento(consulta, new PixSimulado(true)));
        assertEquals("PAGA", servico.buscarCompraPorCPF("52998224725").get(0).getStatus());
    }

    @Test
    void arredondaTotalParaCentavosAntesDeConfirmar() throws Exception {
        Compra compra = compra("Dinheiro");
        compra.setValorTotal(0.10 + 0.20);
        servico.adicionarCompra(compra);
        assertEquals(0.30, servico.buscarCompraPorCPF("52998224725").get(0).getValorTotal());
        assertTrue(servico.confirmarPagamento(compra, new DinheiroSimulado(new BigDecimal("0.30"))));

        Compra menorQueCentavo = compraDeOutroExemplar("Dinheiro");
        menorQueCentavo.setValorTotal(0.001);
        assertThrows(IllegalArgumentException.class, () -> servico.adicionarCompra(menorQueCentavo));
    }
}

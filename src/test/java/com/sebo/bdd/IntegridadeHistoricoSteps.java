package com.sebo.bdd;

import com.sebo.models.Cliente;
import com.sebo.models.Compra;
import com.sebo.models.Funcionario;
import com.sebo.models.Livro;
import java.math.BigDecimal;
import com.sebo.service.ClienteService;
import com.sebo.service.CompraService;
import com.sebo.service.FuncionarioService;
import com.sebo.service.LivroService;
import com.sebo.service.PixSimulado;
import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Entao;
import io.cucumber.java.pt.Quando;
import java.time.LocalDateTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class IntegridadeHistoricoSteps {
    private static final String CPF_ANA = "52998224725";
    private static final String CPF_BRUNO = "00000000191";

    private ClienteService clientes;
    private FuncionarioService funcionarios;
    private LivroService livros;
    private CompraService compras;
    private Livro primeiroExemplar;
    private Livro segundoExemplar;
    private Compra compraAna;
    private Compra compraBruno;
    private int quantidadeInicialClientes;

    @Dado("que há dois clientes fictícios cadastrados")
    public void doisClientesCadastrados() throws Exception {
        prepararClientes();
    }

    @Dado("que há dois clientes e dois exemplares fictícios do mesmo título")
    public void doisClientesEDoisExemplares() throws Exception {
        prepararClientes();
        prepararAcervo();
    }

    @Quando("cada cliente registra uma compra para seu exemplar")
    public void cadaClienteCompraSeuExemplar() throws Exception {
        compraAna = criarCompra(CPF_ANA, primeiroExemplar);
        compraBruno = criarCompra(CPF_BRUNO, segundoExemplar);
        compras.adicionarCompra(compraAna);
        compras.adicionarCompra(compraBruno);
        assertTrue(compras.confirmarPagamento(compraAna, new PixSimulado(true)));
        assertTrue(compras.confirmarPagamento(compraBruno, new PixSimulado(true)));
    }

    @Entao("cada histórico contém apenas a compra do respectivo cliente")
    public void historicosFicamSeparados() throws Exception {
        List<Compra> historicoAna = compras.buscarCompraPorCPF(CPF_ANA);
        List<Compra> historicoBruno = compras.buscarCompraPorCPF(CPF_BRUNO);
        assertEquals(1, historicoAna.size());
        assertEquals(1, historicoBruno.size());
        assertEquals(primeiroExemplar.getId(), historicoAna.get(0).getIdLivro());
        assertEquals(segundoExemplar.getId(), historicoBruno.get(0).getIdLivro());
        assertEquals(compraAna.getIdentidadeRegistro(), historicoAna.get(0).getIdentidadeRegistro());
        assertEquals(compraBruno.getIdentidadeRegistro(), historicoBruno.get(0).getIdentidadeRegistro());
        assertEquals("PAGA", historicoAna.get(0).getStatus());
        assertEquals("PAGA", historicoBruno.get(0).getStatus());
    }

    @Quando("a primeira cliente registra uma compra e seu cadastro é removido")
    public void compraAnaERemoveCadastro() throws Exception {
        compraAna = criarCompra(CPF_ANA, primeiroExemplar);
        compras.adicionarCompra(compraAna);
        assertTrue(clientes.removerCliente(CPF_ANA));
    }

    @Entao("a compra continua no histórico sem o cadastro atual do cliente")
    public void historicoSobreviveRemocaoCliente() throws Exception {
        assertNull(clientes.buscarPorCPF(CPF_ANA));
        List<Compra> historico = compras.buscarCompraPorCPF(CPF_ANA);
        assertEquals(1, historico.size());
        assertEquals(compraAna.getIdentidadeRegistro(), historico.get(0).getIdentidadeRegistro());
        assertEquals(primeiroExemplar.getId(), historico.get(0).getIdLivro());
        assertEquals(compraAna.getIdentidadeRegistro(),
                compras.obterRelatorioCompra(compraAna.getIdentidadeRegistro()).getIdentidadeRegistro());
    }

    @Quando("tento atualizar um CPF válido que não está cadastrado")
    public void atualizarCpfNaoCadastrado() {
        Cliente alteracao = new Cliente();
        alteracao.setNome("Nome não aplicado");
        alteracao.setEmail("nao-aplicar@example.test");
        assertThrows(Exception.class,
                () -> clientes.atualizarCliente("45678912364", alteracao));
    }

    @Entao("os dados e a quantidade dos clientes existentes permanecem iguais")
    public void clientesPermanecemIguais() throws Exception {
        assertEquals(quantidadeInicialClientes, clientes.getTotalClientes());
        assertEquals("Ana", clientes.buscarPorCPF(CPF_ANA).getNome());
        assertEquals("ana@example.test", clientes.buscarPorCPF(CPF_ANA).getEmail());
        assertEquals("Bruno", clientes.buscarPorCPF(CPF_BRUNO).getNome());
        assertEquals("bruno@example.test", clientes.buscarPorCPF(CPF_BRUNO).getEmail());
    }

    @Quando("removo a primeira cliente duas vezes")
    public void removerClienteDuasVezes() throws Exception {
        assertTrue(clientes.removerCliente(CPF_ANA));
        assertThrows(Exception.class, () -> clientes.removerCliente(CPF_ANA));
    }

    @Entao("o segundo cadastro continua intacto")
    public void segundoClienteContinuaIntacto() throws Exception {
        assertEquals(1, clientes.getTotalClientes());
        assertNull(clientes.buscarPorCPF(CPF_ANA));
        assertEquals("Bruno", clientes.buscarPorCPF(CPF_BRUNO).getNome());
        assertEquals("bruno@example.test", clientes.buscarPorCPF(CPF_BRUNO).getEmail());
    }

    @Quando("a primeira cliente registra uma compra pendente para o primeiro ID")
    public void compraPendentePorId() throws Exception {
        compraAna = criarCompra(CPF_ANA, primeiroExemplar);
        compras.adicionarCompra(compraAna);
        assertEquals("PENDENTE", compraAna.getStatus());
    }

    @Quando("uma atualização ambígua por título é rejeitada e o segundo exemplar é alterado")
    public void atualizaSomenteSegundoExemplar() throws Exception {
        assertThrows(IllegalStateException.class,
                () -> livros.atualizarEstado("O Cortiço", "Regular"));
        assertTrue(livros.atualizarEstado(segundoExemplar.getId(), "Gasto"));
    }

    @Entao("a confirmação e o histórico continuam ligados ao primeiro ID")
    public void compraPermaneceNoPrimeiroId() throws Exception {
        assertTrue(compras.confirmarPagamento(compraAna, new PixSimulado(true)));
        Compra relatorio = compras.obterRelatorioCompra(compraAna.getIdentidadeRegistro());
        assertEquals(primeiroExemplar.getId(), relatorio.getIdLivro());
        assertEquals("O Cortiço", relatorio.getTituloLivro());
        assertEquals("PAGA", relatorio.getStatus());
        assertEquals("Bom", livros.buscarPorId(primeiroExemplar.getId()).getEstado());
        assertEquals("Gasto", livros.buscarPorId(segundoExemplar.getId()).getEstado());
    }

    private void prepararClientes() throws Exception {
        clientes = new ClienteService();
        clientes.cadastrarCliente(new Cliente("Ana", CPF_ANA, "ana@example.test", null));
        clientes.cadastrarCliente(new Cliente("Bruno", CPF_BRUNO, "bruno@example.test", null));
        quantidadeInicialClientes = clientes.getTotalClientes();
    }

    private void prepararAcervo() throws Exception {
        funcionarios = new FuncionarioService();
        funcionarios.adicionarFuncionario(new Funcionario("Caio", "11144477735", "Atendente"));
        livros = new LivroService(funcionarios);
        primeiroExemplar = new Livro("O Cortiço", 1890, "Aluísio Azevedo", "Bom", 1, new BigDecimal("25.00"));
        segundoExemplar = new Livro("O Cortiço", 1890, "Aluísio Azevedo", "Regular", 1, new BigDecimal("25.00"));
        livros.adicionarLivro(primeiroExemplar);
        livros.adicionarLivro(segundoExemplar);
        compras = new CompraService(clientes, livros);
    }

    private Compra criarCompra(String cpf, Livro exemplar) {
        Compra compra = new Compra(cpf, "O Cortiço", 1, 25.00, "Pix",
                LocalDateTime.now(), "PAGA");
        compra.setIdLivro(exemplar.getId());
        return compra;
    }
}

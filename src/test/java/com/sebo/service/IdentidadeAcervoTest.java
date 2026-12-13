package com.sebo.service;

import com.sebo.models.Cliente;
import com.sebo.models.Compra;
import com.sebo.models.Funcionario;
import com.sebo.models.Livro;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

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
        return new Livro("O Cortiço", 1890, "Aluísio Azevedo", estado, atendente.getCodigo());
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
}

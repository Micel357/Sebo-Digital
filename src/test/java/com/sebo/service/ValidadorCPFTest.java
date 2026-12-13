package com.sebo.service;

import com.sebo.models.Cliente;
import com.sebo.persistence.InMemoryClienteRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ValidadorCPFTest {
    @Test
    void aceitaFormatoCanonicoMascaraEZerosIniciais() {
        assertEquals("52998224725", ValidadorCPF.normalizarCPF("529.982.247-25"));
        assertEquals("00000000191", ValidadorCPF.normalizarCPF("000.000.001-91"));
        assertEquals("000.000.001-91", ValidadorCPF.formatarCPF("00000000191"));
    }

    @Test
    void rejeitaFormatoDigitosErradosERepeticao() {
        for (String cpf : new String[]{"529A98224725", "529 982 247-25", "529.982.24725",
                "52998224726", "52998224715", "00000000000", "１２９９８２２４７２５"}) {
            assertFalse(ValidadorCPF.validarCPF(cpf), cpf);
            assertThrows(IllegalArgumentException.class, () -> ValidadorCPF.normalizarCPF(cpf));
        }
        assertFalse(ValidadorCPF.validarCPF(null));
    }

    @Test
    void buscaMalformadaNaoEncontraClienteERepositorioExigeChaveCanonica() throws Exception {
        ClienteService servico = new ClienteService();
        servico.cadastrarCliente(new Cliente("Ana", "529.982.247-25", "ana@example.com", null));
        assertNotNull(servico.buscarPorCPF("52998224725"));
        assertThrows(IllegalArgumentException.class, () -> servico.buscarPorCPF("529A98224725"));
        InMemoryClienteRepository repositorio = new InMemoryClienteRepository();
        assertThrows(IllegalArgumentException.class, () -> repositorio.buscarPorCpf("529.982.247-25"));
        assertThrows(IllegalArgumentException.class, () -> repositorio.inserir("52998224725",
                new Cliente("Outra", "11144477735", "outra@example.com", null)));
        Cliente original = new Cliente("Ana", "529.982.247-25", "ana@example.com", null);
        repositorio.inserir("52998224725", original);
        original.setCpf("11144477735");
        repositorio.buscarPorCpf("52998224725").setCpf("11144477735");
        assertEquals("52998224725", repositorio.buscarPorCpf("52998224725").getCpf());
    }
}

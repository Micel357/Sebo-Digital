package com.sebo.persistence;

import com.sebo.models.Cliente;
import com.sebo.service.ClienteService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

/** Escrita opt-in somente em banco local descartável e inicialmente vazio. */
@EnabledIfSystemProperty(named = "sebo.sqlserver.roundtrip", matches = "true")
class SqlServerClienteRoundTripIntegrationTest {
    @Test
    void cadastraBuscaERejeitaDuplicataSemSobrescrever() throws Exception {
        String esperado = System.getProperty("sebo.sqlserver.disposableDatabase", "");
        if (!esperado.matches("SeboDigitalTeste_[A-Za-z0-9_]{8,}")) {
            throw new IllegalArgumentException("Informe o nome exclusivo do banco descartável");
        }
        String url = System.getenv(SqlServerConnectionFactory.URL_ENV);
        if (url == null || (!url.startsWith("jdbc:sqlserver://localhost:")
                && !url.startsWith("jdbc:sqlserver://127.0.0.1:"))) {
            throw new IllegalArgumentException("O teste exige SQL Server acessível apenas via loopback");
        }
        SqlServerConnectionFactory fabrica = SqlServerConnectionFactory.fromEnvironment();
        try (Connection conexao = fabrica.openConnection();
             Statement comando = conexao.createStatement();
             ResultSet resultado = comando.executeQuery("SELECT DB_NAME()")) {
            assertTrue(resultado.next());
            assertEquals(esperado, resultado.getString(1), "O destino deve ser o banco descartável identificado");
        }

        SqlServerClienteRepository repositorio = new SqlServerClienteRepository(fabrica);
        assertEquals(0, repositorio.contar(), "O banco descartável deve estar inicialmente vazio");
        ClienteService servico = new ClienteService(repositorio);
        String cpf = "00000000191";
        try {
            assertTrue(servico.cadastrarCliente(new Cliente("Cliente Fictício", "000.000.001-91",
                    "ficticio@example.invalid", "81900000000")));
            Cliente semMascara = servico.buscarPorCPF(cpf);
            Cliente comMascara = servico.buscarPorCPF("000.000.001-91");
            assertEquals(cpf, semMascara.getCpf());
            assertEquals("Cliente Fictício", semMascara.getNome());
            assertEquals("ficticio@example.invalid", comMascara.getEmail());
            assertEquals("81900000000", comMascara.getTelefone());
            Cliente alteracao = new Cliente();
            alteracao.setEmail("atualizado@example.invalid");
            assertTrue(servico.atualizarCliente(cpf, alteracao));
            assertEquals("atualizado@example.invalid", servico.buscarPorCPF(cpf).getEmail());
            Exception duplicado = assertThrows(Exception.class,
                    () -> servico.cadastrarCliente(new Cliente("Sobrescrito", cpf,
                            "outro@example.invalid", "81911111111")));
            assertEquals("CPF já existe", duplicado.getMessage());
            assertEquals("Cliente Fictício", servico.buscarPorCPF(cpf).getNome());
            assertEquals("atualizado@example.invalid", servico.buscarPorCPF(cpf).getEmail());
        } finally {
            if (repositorio.existePorCpf(cpf)) {
                servico.removerCliente(cpf);
            }
        }
        assertEquals(0, repositorio.contar());
    }
}

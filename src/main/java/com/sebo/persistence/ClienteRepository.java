package com.sebo.persistence;

import com.sebo.models.Cliente;
import com.sebo.service.ValidadorCPF;

/** Operações de persistência usadas pelo serviço de clientes. */
public interface ClienteRepository {
    static void exigirCpfCanonico(String cpf) {
        if (!ValidadorCPF.validarCPF(cpf) || !cpf.equals(ValidadorCPF.normalizarCPF(cpf))) {
            throw new IllegalArgumentException("CPF canônico inválido");
        }
    }

    static void exigirClienteCorrespondente(String cpfCanonico, Cliente cliente) {
        exigirCpfCanonico(cpfCanonico);
        if (cliente == null || !cpfCanonico.equals(ValidadorCPF.normalizarCPF(cliente.getCpf()))) {
            throw new IllegalArgumentException("CPF do cliente não corresponde à chave");
        }
    }
    boolean existePorCpf(String cpfNormalizado);

    Cliente buscarPorCpf(String cpfNormalizado);

    void inserir(String cpfNormalizado, Cliente cliente);

    boolean atualizar(String cpfNormalizado, Cliente cliente);

    boolean remover(String cpfNormalizado);

    int contar();
}

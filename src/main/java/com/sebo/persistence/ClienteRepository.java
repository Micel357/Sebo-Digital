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
    boolean existePorCpf(String cpfNormalizado);

    Cliente buscarPorCpf(String cpfNormalizado);

    void inserir(String cpfNormalizado, Cliente cliente);

    boolean atualizar(String cpfNormalizado, Cliente cliente);

    boolean remover(String cpfNormalizado);

    int contar();
}

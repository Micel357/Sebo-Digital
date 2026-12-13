package com.sebo.service;

import com.sebo.models.Cliente;
import com.sebo.persistence.ClienteDuplicadoException;
import com.sebo.persistence.ClienteRepository;
import com.sebo.persistence.InMemoryClienteRepository;

import java.util.Objects;

public class ClienteService {
    private final ClienteRepository clientes;

    public ClienteService() {
        this(new InMemoryClienteRepository());
    }

    public ClienteService(ClienteRepository clientes) {
        this.clientes = Objects.requireNonNull(clientes, "O repositório de clientes é obrigatório");
    }

    public boolean cadastrarCliente(Cliente cliente) throws Exception {
        if (cliente == null) {
            throw new Exception("Cliente não pode ser nulo");
        }

        if (cliente.getNome() == null || cliente.getNome().isEmpty()) {
            throw new Exception("Nome é obrigatório");
        }

        if (cliente.getCpf() == null || cliente.getCpf().isEmpty()) {
            throw new Exception("CPF é obrigatório");
        }

        if (cliente.getEmail() == null || cliente.getEmail().isEmpty()) {
            throw new Exception("E-mail é obrigatório");
        }

        if (!ValidadorCPF.validarCPF(cliente.getCpf())) {
            throw new Exception("CPF inválido: use 11 dígitos ASCII ou a máscara XXX.XXX.XXX-XX com dígitos verificadores válidos");
        }

        String cpfNormalizado = ValidadorCPF.normalizarCPF(cliente.getCpf());

        if (clientes.existePorCpf(cpfNormalizado)) {
            throw new Exception("CPF já existe");
        }

        if (cliente.getTelefone() == null || cliente.getTelefone().isEmpty()) {
            cliente.setTelefone("81900000000");
        }

        try {
            clientes.inserir(cpfNormalizado, cliente);
        } catch (ClienteDuplicadoException exception) {
            throw new Exception("CPF já existe", exception);
        }
        return true;
    }

    public Cliente buscarPorCPF(String cpf) throws Exception {
        if (cpf == null || cpf.isEmpty()) {
            throw new Exception("CPF não pode ser vazio");
        }

        String cpfNormalizado = ValidadorCPF.normalizarCPF(cpf);
        return clientes.buscarPorCpf(cpfNormalizado);
    }

    public boolean atualizarCliente(String cpf, Cliente clienteAtualizado) throws Exception {
        if (cpf == null || cpf.isEmpty()) {
            throw new Exception("CPF não pode ser vazio");
        }

        if (clienteAtualizado == null) {
            throw new Exception("Cliente atualizado não pode ser nulo");
        }

        String cpfNormalizado = ValidadorCPF.normalizarCPF(cpf);

        if (!clientes.existePorCpf(cpfNormalizado)) {
            throw new Exception("Cliente não encontrado");
        }

        Cliente cliente = clientes.buscarPorCpf(cpfNormalizado);
        if (clienteAtualizado.getNome() != null) {
            cliente.setNome(clienteAtualizado.getNome());
        }
        if (clienteAtualizado.getEmail() != null) {
            cliente.setEmail(clienteAtualizado.getEmail());
        }
        if (clienteAtualizado.getTelefone() != null) {
            cliente.setTelefone(clienteAtualizado.getTelefone());
        }

        if (!clientes.atualizar(cpfNormalizado, cliente)) {
            throw new Exception("Cliente não encontrado");
        }

        return true;
    }

    public boolean removerCliente(String cpf) throws Exception {
        if (cpf == null || cpf.isEmpty()) {
            throw new Exception("CPF não pode ser vazio");
        }

        String cpfNormalizado = ValidadorCPF.normalizarCPF(cpf);

        if (!clientes.existePorCpf(cpfNormalizado) || !clientes.remover(cpfNormalizado)) {
            throw new Exception("Cliente não encontrado");
        }

        return true;
    }

    public int getTotalClientes() {
        return clientes.contar();
    }
}

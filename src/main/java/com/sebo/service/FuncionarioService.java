package com.sebo.service;

import com.sebo.models.Funcionario;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class FuncionarioService {
    private final Map<Integer, Funcionario> funcionarios = new HashMap<>();
    private final Map<String, Integer> codigosPorCpf = new HashMap<>();
    private final Set<UUID> identidades = new HashSet<>();
    private int proximoCodigo = 1;

    public boolean adicionarFuncionario(Funcionario funcionario) throws Exception {
        if (funcionario == null) {
            throw new Exception("Funcionário não pode ser nulo");
        }

        if (funcionario.getNome() == null || funcionario.getNome().trim().isEmpty()) {
            throw new Exception("Nome, CPF e Função são obrigatórios");
        }

        if (funcionario.getCpf() == null || funcionario.getCpf().trim().isEmpty()) {
            throw new Exception("Nome, CPF e Função são obrigatórios");
        }

        if (funcionario.getFuncao() == null || funcionario.getFuncao().trim().isEmpty()) {
            throw new Exception("Nome, CPF e Função são obrigatórios");
        }

        if (!ValidadorCPF.validarCPF(funcionario.getCpf())) {
            throw new Exception("CPF inválido");
        }

        String cpfNormalizado = ValidadorCPF.normalizarCPF(funcionario.getCpf());

        if (codigosPorCpf.containsKey(cpfNormalizado) || identidades.contains(funcionario.getIdentidadeCadastro())
                || funcionarios.containsKey(funcionario.getCodigo())) {
            throw new Exception("CPF já cadastrado");
        }

        int codigo = proximoCodigo++;
        Funcionario registro = funcionario.copia();
        registro.setCpf(cpfNormalizado);
        registro.setCodigo(codigo);
        funcionarios.put(codigo, registro);
        codigosPorCpf.put(cpfNormalizado, codigo);
        identidades.add(funcionario.getIdentidadeCadastro());
        funcionario.setCodigo(codigo);
        return true;
    }

    public Funcionario buscarPorCPF(String cpf) throws Exception {
        if (cpf == null || cpf.isEmpty()) {
            throw new Exception("CPF não pode ser vazio");
        }

        String cpfNormalizado = ValidadorCPF.normalizarCPF(cpf);
        Integer codigo = codigosPorCpf.get(cpfNormalizado);
        return codigo == null ? null : funcionarios.get(codigo).copia();
    }

    public boolean existeFuncionario(int codigoFuncionario) {
        return funcionarios.containsKey(codigoFuncionario);
    }

    public Funcionario buscarPorCodigo(int codigo) {
        Funcionario registro = funcionarios.get(codigo);
        return registro == null ? null : registro.copia();
    }

    public int getTotalFuncionarios() {
        return funcionarios.size();
    }

    public void limpar() {
        funcionarios.clear();
        codigosPorCpf.clear();
        identidades.clear();
    }
}

package com.sebo.models;

import java.util.UUID;

public class Funcionario {
    private UUID identidadeCadastro = UUID.randomUUID();
    private int codigo;
    private String nome;
    private String cpf;
    private String funcao;

    public Funcionario() {
    }

    public Funcionario(String nome, String cpf, String funcao) {
        this.nome = nome;
        this.cpf = cpf;
        this.funcao = funcao;
    }

    public String getNome() {
        return nome;
    }

    public int getCodigo() {
        return codigo;
    }

    public UUID getIdentidadeCadastro() {
        return identidadeCadastro;
    }

    public Funcionario copia() {
        Funcionario copia = new Funcionario(nome, cpf, funcao);
        copia.codigo = codigo;
        copia.identidadeCadastro = identidadeCadastro;
        return copia;
    }

    public void setCodigo(int codigo) {
        this.codigo = codigo;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getCpf() {
        return cpf;
    }

    public void setCpf(String cpf) {
        this.cpf = cpf;
    }

    public String getFuncao() {
        return funcao;
    }

    public void setFuncao(String funcao) {
        this.funcao = funcao;
    }

    @Override
    public String toString() {
        return "Funcionario{" +
                "nome='" + nome + '\'' +
                ", cpf='[REDACTED]'" +
                ", funcao='" + funcao + '\'' +
                '}';
    }
}

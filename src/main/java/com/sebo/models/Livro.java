package com.sebo.models;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

public class Livro {
    private UUID identidadeCadastro = UUID.randomUUID();
    private long id;
    private String titulo;
    private int ano;
    private String autor;
    private String estado;
    private BigDecimal preco;
    private int codigoFuncionario;

    public Livro() {
    }

    public Livro(String titulo, int ano, String autor, String estado, int codigoFuncionario) {
        this.titulo = titulo;
        this.ano = ano;
        this.autor = autor;
        this.estado = estado;
        this.codigoFuncionario = codigoFuncionario;
    }

    public Livro(String titulo, int ano, String autor, String estado, int codigoFuncionario, BigDecimal preco) {
        this(titulo, ano, autor, estado, codigoFuncionario);
        setPreco(preco);
    }

    public BigDecimal getPreco() {
        return preco;
    }

    public void setPreco(BigDecimal preco) {
        if (preco == null || preco.signum() <= 0) {
            throw new IllegalArgumentException("Preço deve ser positivo");
        }
        try {
            this.preco = preco.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException erro) {
            throw new IllegalArgumentException("Preço deve ser expresso em centavos inteiros", erro);
        }
    }

    public String getTitulo() {
        return titulo;
    }

    public long getId() {
        return id;
    }

    public UUID getIdentidadeCadastro() {
        return identidadeCadastro;
    }

    public Livro copia() {
        Livro copia = new Livro(titulo, ano, autor, estado, codigoFuncionario);
        copia.id = id;
        copia.preco = preco;
        copia.identidadeCadastro = identidadeCadastro;
        return copia;
    }

    public void setId(long id) {
        this.id = id;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public int getAno() {
        return ano;
    }

    public void setAno(int ano) {
        this.ano = ano;
    }

    public String getAutor() {
        return autor;
    }

    public void setAutor(String autor) {
        this.autor = autor;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public int getCodigoFuncionario() {
        return codigoFuncionario;
    }

    public void setCodigoFuncionario(int codigoFuncionario) {
        this.codigoFuncionario = codigoFuncionario;
    }

    @Override
    public String toString() {
        return "Livro{" +
                "titulo='" + titulo + '\'' +
                ", ano=" + ano +
                ", autor='" + autor + '\'' +
                ", estado='" + estado + '\'' +
                ", codigoFuncionario=" + codigoFuncionario +
                '}';
    }
}

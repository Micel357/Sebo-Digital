package com.sebo.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public class Compra {
    private UUID identidadeRegistro = UUID.randomUUID();
    private String cpfCliente;
    private String tituloLivro;
    private long idLivro;
    private int quantidade;
    private BigDecimal valorTotal;
    private String formaPagamento;
    private LocalDateTime dataHora;
    private String status;

    public Compra() {
    }

    /** Compatibilidade com chamadas antigas. O valor informado não é o preço da venda. */
    @Deprecated
    public Compra(String cpfCliente, String tituloLivro, int quantidade, double valorTotal,
                  String formaPagamento, LocalDateTime dataHora, String status) {
        this(cpfCliente, tituloLivro, quantidade, formaPagamento, dataHora, status);
        setValorTotal(valorTotal);
    }

    private Compra(String cpfCliente, String tituloLivro, int quantidade,
                   String formaPagamento, LocalDateTime dataHora, String status) {
        this.cpfCliente = cpfCliente;
        this.tituloLivro = tituloLivro;
        this.quantidade = quantidade;
        this.formaPagamento = formaPagamento;
        this.dataHora = dataHora;
        this.status = status;
    }

    public Compra(String cpfCliente, long idLivro, String formaPagamento, LocalDateTime dataHora) {
        this(cpfCliente, null, 1, formaPagamento, dataHora, null);
        this.idLivro = idLivro;
    }

    public String getCpfCliente() {
        return cpfCliente;
    }

    public void setCpfCliente(String cpfCliente) {
        this.cpfCliente = cpfCliente;
    }

    public String getTituloLivro() {
        return tituloLivro;
    }

    public long getIdLivro() {
        return idLivro;
    }

    public void setIdLivro(long idLivro) {
        this.idLivro = idLivro;
    }

    public void setTituloLivro(String tituloLivro) {
        this.tituloLivro = tituloLivro;
    }

    public int getQuantidade() {
        return quantidade;
    }

    public void setQuantidade(int quantidade) {
        this.quantidade = quantidade;
    }

    /** Valor exato do registro; null antes de o serviço definir o total. */
    public BigDecimal getValorTotalExato() {
        return valorTotal;
    }

    public void setValorTotalExato(BigDecimal valorTotal) {
        this.valorTotal = valorTotal;
    }

    @Deprecated
    public double getValorTotal() {
        return valorTotal == null ? 0.0 : valorTotal.doubleValue();
    }

    @Deprecated
    public void setValorTotal(double valorTotal) {
        this.valorTotal = Double.isFinite(valorTotal) ? BigDecimal.valueOf(valorTotal) : null;
    }

    public String getFormaPagamento() {
        return formaPagamento;
    }

    public void setFormaPagamento(String formaPagamento) {
        this.formaPagamento = formaPagamento;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }

    public void setDataHora(LocalDateTime dataHora) {
        this.dataHora = dataHora;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    /** Identidade imutável desta compra, preservada nas cópias para consulta. */
    public UUID getIdentidadeRegistro() {
        return identidadeRegistro;
    }

    public Compra copia() {
        Compra copia = new Compra(cpfCliente, tituloLivro, quantidade, formaPagamento, dataHora, status);
        copia.valorTotal = valorTotal;
        copia.identidadeRegistro = identidadeRegistro;
        copia.idLivro = idLivro;
        return copia;
    }

    @Override
    public String toString() {
        return "Compra{" +
                "cpfCliente='[REDACTED]'" +
                ", tituloLivro='" + tituloLivro + '\'' +
                ", quantidade=" + quantidade +
                ", valorTotal=" + valorTotal +
                ", formaPagamento='" + formaPagamento + '\'' +
                ", dataHora=" + dataHora +
                ", status='" + status + '\'' +
                '}';
    }
}

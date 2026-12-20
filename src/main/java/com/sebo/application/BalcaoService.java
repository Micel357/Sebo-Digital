package com.sebo.application;

import com.sebo.models.Cliente;
import com.sebo.models.Compra;
import com.sebo.models.Livro;
import com.sebo.service.ClienteService;
import com.sebo.service.CompraService;
import com.sebo.service.DinheiroSimulado;
import com.sebo.service.EstrategiaPagamento;
import com.sebo.service.LivroService;
import com.sebo.service.PixSimulado;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;

/** Casos de uso locais do balcão; regras de preço, pagamento e estoque ficam no núcleo. */
public final class BalcaoService {
    private final LivroService livros;
    private final ClienteService clientes;
    private final CompraService compras;
    private final Clock relogio;

    public BalcaoService(LivroService livros, ClienteService clientes, CompraService compras, Clock relogio) {
        this.livros = Objects.requireNonNull(livros);
        this.clientes = Objects.requireNonNull(clientes);
        this.compras = Objects.requireNonNull(compras);
        this.relogio = Objects.requireNonNull(relogio);
    }

    /** Campo vazio lista todo o acervo; o filtro procura parte do título sem distinguir caixa. */
    public List<ItemCatalogo> consultarCatalogo(String termo) {
        String filtro = termo == null ? "" : termo.strip().toLowerCase(Locale.ROOT);
        List<ItemCatalogo> catalogo = new ArrayList<>();
        for (Livro livro : livros.listarExemplares()) {
            if (livro.getTitulo().toLowerCase(Locale.ROOT).contains(filtro)) {
                catalogo.add(new ItemCatalogo(livro, compras.exemplarDisponivel(livro.getId())));
            }
        }
        return List.copyOf(catalogo);
    }

    /** Retorna apenas o nome para confirmação visual; não expõe CPF, e-mail ou telefone. */
    public String consultarNomeCliente(String cpf) throws Exception {
        Cliente cliente = clientes.buscarPorCPF(cpf);
        if (cliente == null) {
            throw new NoSuchElementException("Cliente não encontrado");
        }
        return cliente.getNome();
    }

    /** Não recebe total do operador. O serviço de compras busca o preço do exemplar. */
    public Venda registrarVenda(String cpf, long idExemplar, MeioPagamento meio) throws Exception {
        if (idExemplar <= 0) {
            throw new IllegalArgumentException("Escolha um exemplar válido");
        }
        if (meio == null) {
            throw new IllegalArgumentException("Escolha a forma de pagamento");
        }
        Compra venda = new Compra(cpf, idExemplar, meio.descricao, LocalDateTime.now(relogio));
        compras.adicionarCompra(venda);
        return consultarVenda(venda.getIdentidadeRegistro());
    }

    /** Em caso de recusa, retorna a venda ainda pendente. Consulte o status para informar a UI. */
    public Venda confirmarPix(UUID idVenda, boolean aprovacaoSimulada) {
        return confirmar(idVenda, new PixSimulado(aprovacaoSimulada));
    }

    public Venda confirmarDinheiro(UUID idVenda, BigDecimal recebido) {
        if (recebido == null || recebido.signum() < 0) {
            throw new IllegalArgumentException("Informe um valor recebido não negativo");
        }
        BigDecimal emCentavos;
        try {
            emCentavos = recebido.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException erro) {
            throw new IllegalArgumentException("O valor recebido deve ser informado em centavos inteiros", erro);
        }
        return confirmar(idVenda, new DinheiroSimulado(emCentavos));
    }

    private Venda confirmar(UUID idVenda, EstrategiaPagamento estrategia) {
        compras.confirmarPagamento(exigirCompra(idVenda), estrategia);
        return consultarVenda(idVenda);
    }

    public Venda cancelarVenda(UUID idVenda) {
        compras.cancelarCompra(exigirCompra(idVenda).getIdentidadeRegistro());
        return consultarVenda(idVenda);
    }

    public Venda consultarVenda(UUID idVenda) {
        return new Venda(exigirCompra(idVenda));
    }

    /** Só uma venda paga gera comprovante. O valor já é o snapshot salvo na compra. */
    public Venda consultarComprovante(UUID idVenda) {
        Venda venda = consultarVenda(idVenda);
        if (venda.getStatus() != StatusVenda.PAGA) {
            throw new IllegalStateException("Comprovante disponível apenas para venda paga");
        }
        return venda;
    }

    private Compra exigirCompra(UUID idVenda) {
        if (idVenda == null) {
            throw new IllegalArgumentException("Informe o ID da venda");
        }
        Compra compra = compras.obterRelatorioCompra(idVenda);
        if (compra == null) {
            throw new NoSuchElementException("Venda não encontrada");
        }
        return compra;
    }

    public enum MeioPagamento {
        PIX("Pix"), DINHEIRO("Dinheiro");
        private final String descricao;
        MeioPagamento(String descricao) { this.descricao = descricao; }
        public String getDescricao() { return descricao; }
    }

    public enum StatusVenda { PENDENTE, PAGA, CANCELADA }

    public static final class ItemCatalogo {
        private final long id;
        private final String titulo;
        private final String autor;
        private final String estado;
        private final BigDecimal preco;
        private final boolean disponivel;

        private ItemCatalogo(Livro livro, boolean disponivel) {
            this.id = livro.getId();
            this.titulo = livro.getTitulo();
            this.autor = livro.getAutor();
            this.estado = livro.getEstado();
            this.preco = livro.getPreco();
            this.disponivel = disponivel;
        }

        public long getId() { return id; }
        public String getTitulo() { return titulo; }
        public String getAutor() { return autor; }
        public String getEstado() { return estado; }
        public BigDecimal getPreco() { return preco; }
        public boolean isDisponivel() { return disponivel; }
    }

    /** Projeção imutável sem contato ou documento pessoal. */
    public static final class Venda {
        private final UUID id;
        private final long idExemplar;
        private final String titulo;
        private final BigDecimal total;
        private final String meio;
        private final LocalDateTime dataHora;
        private final StatusVenda status;

        private Venda(Compra compra) {
            this.id = compra.getIdentidadeRegistro();
            this.idExemplar = compra.getIdLivro();
            this.titulo = compra.getTituloLivro();
            this.total = compra.getValorTotalExato();
            this.meio = compra.getFormaPagamento();
            this.dataHora = compra.getDataHora();
            this.status = StatusVenda.valueOf(compra.getStatus());
        }

        public UUID getId() { return id; }
        public long getIdExemplar() { return idExemplar; }
        public String getTitulo() { return titulo; }
        public BigDecimal getTotal() { return total; }
        public String getMeio() { return meio; }
        public LocalDateTime getDataHora() { return dataHora; }
        public StatusVenda getStatus() { return status; }
    }
}

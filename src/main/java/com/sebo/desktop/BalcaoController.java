package com.sebo.desktop;

import com.sebo.application.BalcaoService;
import com.sebo.application.BalcaoService.ItemCatalogo;
import com.sebo.application.BalcaoService.MeioPagamento;
import com.sebo.application.BalcaoService.StatusVenda;
import com.sebo.application.BalcaoService.Venda;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;

/** Adaptador JavaFX: apresenta dados e chama exclusivamente os casos de uso do balcão. */
public final class BalcaoController {
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Locale PT_BR = new Locale("pt", "BR");
    private static final String VALOR_DECIMAL = "(?:[0-9]+)(?:[,.][0-9]{1,2})?";

    private final BalcaoService balcao;
    private final Map<String, String> clientesDemo;

    @FXML private TextField filtroCatalogo;
    @FXML private ComboBox<String> clienteCombo;
    @FXML private ComboBox<MeioPagamento> meioPagamentoCombo;
    @FXML private TextField dinheiroRecebido;
    @FXML private TableView<ItemCatalogo> catalogoTabela;
    @FXML private TableColumn<ItemCatalogo, Long> idColuna;
    @FXML private TableColumn<ItemCatalogo, String> tituloColuna;
    @FXML private TableColumn<ItemCatalogo, String> autorColuna;
    @FXML private TableColumn<ItemCatalogo, String> estadoColuna;
    @FXML private TableColumn<ItemCatalogo, BigDecimal> precoColuna;
    @FXML private TableColumn<ItemCatalogo, Boolean> disponibilidadeColuna;
    @FXML private Button iniciarVendaBotao;
    @FXML private Button pixAprovadoBotao;
    @FXML private Button pixRecusadoBotao;
    @FXML private Button dinheiroBotao;
    @FXML private Button cancelarVendaBotao;
    @FXML private Button comprovanteBotao;
    @FXML private Label clienteSelecionado;
    @FXML private Label vendaAtual;
    @FXML private Label mensagem;
    @FXML private TextArea recibo;

    private String cpfSelecionado;
    private UUID idVendaAtual;
    private MeioPagamento meioPagamentoVendaAtual;
    private StatusVenda statusVendaAtual;

    public BalcaoController(BalcaoService balcao, Map<String, String> clientesDemo) {
        this.balcao = balcao;
        this.clientesDemo = clientesDemo;
    }

    @FXML
    private void initialize() {
        idColuna.setCellValueFactory(new PropertyValueFactory<>("id"));
        tituloColuna.setCellValueFactory(new PropertyValueFactory<>("titulo"));
        autorColuna.setCellValueFactory(new PropertyValueFactory<>("autor"));
        estadoColuna.setCellValueFactory(new PropertyValueFactory<>("estado"));
        precoColuna.setCellValueFactory(new PropertyValueFactory<>("preco"));
        precoColuna.setCellFactory(coluna -> new TableCell<ItemCatalogo, BigDecimal>() {
            @Override
            protected void updateItem(BigDecimal preco, boolean vazio) {
                super.updateItem(preco, vazio);
                setText(vazio ? null : preco == null ? "Não informado" : formatarMoeda(preco));
            }
        });
        disponibilidadeColuna.setCellValueFactory(new PropertyValueFactory<>("disponivel"));
        disponibilidadeColuna.setCellFactory(coluna -> new TableCell<ItemCatalogo, Boolean>() {
            @Override
            protected void updateItem(Boolean disponivel, boolean vazio) {
                super.updateItem(disponivel, vazio);
                setText(vazio || disponivel == null ? null : disponivel ? "Disponível" : "Indisponível");
            }
        });
        clienteCombo.setItems(FXCollections.observableArrayList(clientesDemo.keySet()));
        meioPagamentoCombo.setItems(FXCollections.observableArrayList(MeioPagamento.values()));
        meioPagamentoCombo.setValue(MeioPagamento.PIX);
        meioPagamentoCombo.setConverter(new javafx.util.StringConverter<MeioPagamento>() {
            @Override public String toString(MeioPagamento meio) {
                return meio == null ? "" : meio.getDescricao();
            }
            @Override public MeioPagamento fromString(String texto) { return null; }
        });
        filtroCatalogo.textProperty().addListener((observavel, anterior, atual) -> atualizarCatalogo());
        clienteCombo.valueProperty().addListener((observavel, anterior, atual) -> {
            if (!java.util.Objects.equals(anterior, atual)) {
                cpfSelecionado = null;
                clienteSelecionado.setText("Confirme o cliente novamente para a próxima venda.");
            }
            atualizarAcoes();
        });
        catalogoTabela.getSelectionModel().selectedItemProperty().addListener((observavel, anterior, atual) -> {
            if (atual != null) {
                mensagem.setText("Selecionado: exemplar " + atual.getId() + " · " + atual.getTitulo());
            }
            atualizarAcoes();
        });
        atualizarCatalogo();
        atualizarAcoes();
    }

    @FXML
    private void atualizarCatalogo() {
        String filtro = filtroCatalogo == null ? "" : filtroCatalogo.getText();
        List<ItemCatalogo> itens = balcao.consultarCatalogo(filtro);
        catalogoTabela.setItems(FXCollections.observableArrayList(itens));
        atualizarAcoes();
    }

    @FXML
    private void selecionarCliente() {
        String nomeEscolhido = clienteCombo.getValue();
        if (nomeEscolhido == null) {
            mostrarMensagem("Escolha um cliente de demonstração.", true);
            return;
        }
        try {
            String cpf = clientesDemo.get(nomeEscolhido);
            String nomeConfirmado = balcao.consultarNomeCliente(cpf);
            cpfSelecionado = cpf;
            clienteSelecionado.setText("Cliente selecionado: " + nomeConfirmado);
            mostrarMensagem("Cliente confirmado para a venda.", false);
            atualizarAcoes();
        } catch (Exception erro) {
            mostrarMensagem("Não foi possível selecionar o cliente: " + erro.getMessage(), true);
        }
    }

    @FXML
    private void iniciarVenda() {
        if (vendaPendente()) {
            mostrarMensagem("Conclua ou cancele a venda pendente antes de iniciar outra.", true);
            atualizarAcoes();
            return;
        }
        ItemCatalogo exemplar = catalogoTabela.getSelectionModel().getSelectedItem();
        MeioPagamento meioEscolhido = meioPagamentoCombo.getValue();
        if (cpfSelecionado == null) {
            mostrarMensagem("Selecione um cliente antes de iniciar a venda.", true);
            return;
        }
        if (exemplar == null) {
            mostrarMensagem("Selecione um exemplar do catálogo.", true);
            return;
        }
        if (!exemplar.isDisponivel()) {
            mostrarMensagem("Este exemplar não está disponível para uma nova venda.", true);
            return;
        }
        if (meioEscolhido == null) {
            mostrarMensagem("Escolha a forma de pagamento.", true);
            return;
        }
        try {
            Venda venda = balcao.registrarVenda(cpfSelecionado, exemplar.getId(), meioEscolhido);
            idVendaAtual = venda.getId();
            meioPagamentoVendaAtual = meioEscolhido;
            statusVendaAtual = venda.getStatus();
            exibirVenda(venda);
            recibo.setText("O comprovante fica disponível depois da confirmação.");
            atualizarCatalogo();
            atualizarAcoes();
            mostrarMensagem("Venda pendente registrada. Confirme ou cancele.", false);
        } catch (Exception erro) {
            mostrarMensagem("Venda não iniciada: " + erro.getMessage(), true);
        }
    }

    @FXML
    private void confirmarPixAprovado() {
        executarConfirmacao(MeioPagamento.PIX, () -> balcao.confirmarPix(idVendaAtual, true));
    }

    @FXML
    private void recusarPix() {
        executarConfirmacao(MeioPagamento.PIX, () -> balcao.confirmarPix(idVendaAtual, false));
    }

    @FXML
    private void confirmarDinheiro() {
        try {
            BigDecimal recebido = parsearDinheiro(dinheiroRecebido.getText());
            executarConfirmacao(MeioPagamento.DINHEIRO, () -> balcao.confirmarDinheiro(idVendaAtual, recebido));
        } catch (IllegalArgumentException erro) {
            mostrarMensagem(erro.getMessage(), true);
        }
    }

    static BigDecimal parsearDinheiro(String texto) {
        String entrada = texto == null ? "" : texto.trim();
        if (!entrada.matches(VALOR_DECIMAL)) {
            throw new IllegalArgumentException("Informe valor positivo com até duas casas decimais, usando vírgula ou ponto e sem separador de milhar.");
        }
        BigDecimal valor;
        try {
            valor = new BigDecimal(entrada.replace(',', '.')).setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException erro) {
            throw new IllegalArgumentException("O valor recebido deve ter no máximo duas casas decimais.", erro);
        }
        if (valor.signum() <= 0) {
            throw new IllegalArgumentException("Informe um valor recebido maior que zero.");
        }
        return valor;
    }

    @FXML
    private void cancelarVenda() {
        if (!vendaPendente()) {
            mostrarMensagem("Não há venda pendente para cancelar.", true);
            return;
        }
        try {
            Venda venda = balcao.cancelarVenda(idVendaAtual);
            statusVendaAtual = venda.getStatus();
            exibirVenda(venda);
            recibo.setText("Venda cancelada; não há comprovante de pagamento.");
            atualizarCatalogo();
            atualizarAcoes();
            mostrarMensagem("Venda cancelada sem baixar o exemplar.", false);
        } catch (Exception erro) {
            mostrarMensagem("Não foi possível cancelar: " + erro.getMessage(), true);
        }
    }

    @FXML
    private void consultarComprovante() {
        if (idVendaAtual == null || statusVendaAtual != StatusVenda.PAGA) {
            mostrarMensagem("O botão consulta o comprovante da venda atual, após o pagamento aprovado.", true);
            atualizarAcoes();
            return;
        }
        try {
            Venda venda = balcao.consultarComprovante(idVendaAtual);
            exibirVenda(venda);
            recibo.setText("COMPROVANTE DE VENDA\n"
                    + "Venda: " + venda.getId() + "\n"
                    + "Exemplar: " + venda.getIdExemplar() + " · " + venda.getTitulo() + "\n"
                    + "Total: " + formatarMoeda(venda.getTotal()) + "\n"
                    + "Pagamento: " + venda.getMeio() + "\n"
                    + "Data: " + venda.getDataHora().format(DATA_HORA) + "\n"
                    + "Status: " + venda.getStatus());
            mostrarMensagem("Comprovante carregado pelo ID da venda atual.", false);
        } catch (Exception erro) {
            recibo.setText("Comprovante indisponível até a aprovação do pagamento.");
            mostrarMensagem(erro.getMessage(), true);
        }
    }

    private void executarConfirmacao(MeioPagamento esperado, Confirmacao confirmacao) {
        if (!vendaPendente() || meioPagamentoVendaAtual != esperado) {
            mostrarMensagem("A ação não corresponde ao meio de pagamento da venda pendente.", true);
            atualizarAcoes();
            return;
        }
        try {
            Venda venda = confirmacao.confirmar();
            statusVendaAtual = venda.getStatus();
            exibirVenda(venda);
            atualizarCatalogo();
            atualizarAcoes();
            if (venda.getStatus() == StatusVenda.PAGA) {
                mostrarMensagem("Pagamento simulado aprovado. Consulte o comprovante.", false);
            } else {
                mostrarMensagem("Pagamento recusado; a venda segue pendente e pode ser tentada novamente.", true);
            }
        } catch (Exception erro) {
            mostrarMensagem("Não foi possível confirmar: " + erro.getMessage(), true);
        }
    }

    private boolean vendaPendente() {
        return idVendaAtual != null && statusVendaAtual == StatusVenda.PENDENTE;
    }

    private void atualizarAcoes() {
        if (iniciarVendaBotao == null) {
            return;
        }
        boolean pendente = vendaPendente();
        ItemCatalogo exemplar = catalogoTabela.getSelectionModel().getSelectedItem();
        boolean podeIniciar = cpfSelecionado != null && exemplar != null && exemplar.isDisponivel();
        iniciarVendaBotao.setDisable(pendente || !podeIniciar || meioPagamentoCombo.getValue() == null);
        meioPagamentoCombo.setDisable(pendente);
        pixAprovadoBotao.setDisable(!pendente || meioPagamentoVendaAtual != MeioPagamento.PIX);
        pixRecusadoBotao.setDisable(!pendente || meioPagamentoVendaAtual != MeioPagamento.PIX);
        dinheiroRecebido.setDisable(!pendente || meioPagamentoVendaAtual != MeioPagamento.DINHEIRO);
        dinheiroBotao.setDisable(!pendente || meioPagamentoVendaAtual != MeioPagamento.DINHEIRO);
        cancelarVendaBotao.setDisable(!pendente);
        comprovanteBotao.setDisable(statusVendaAtual != StatusVenda.PAGA);
    }

    private void exibirVenda(Venda venda) {
        vendaAtual.setText("Venda " + venda.getId() + " · exemplar " + venda.getIdExemplar()
                + " · " + formatarMoeda(venda.getTotal()) + " · " + venda.getStatus());
    }

    private static String formatarMoeda(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(PT_BR).format(valor);
    }

    private void mostrarMensagem(String texto, boolean erro) {
        mensagem.setText(texto);
        mensagem.getStyleClass().removeAll("message-error", "message-ok");
        mensagem.getStyleClass().add(erro ? "message-error" : "message-ok");
    }

    @FunctionalInterface
    private interface Confirmacao {
        Venda confirmar();
    }
}

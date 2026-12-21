package com.sebo.desktop;

import com.sebo.application.BalcaoService;
import com.sebo.application.BalcaoService.ItemCatalogo;
import com.sebo.application.BalcaoService.MeioPagamento;
import com.sebo.models.Cliente;
import com.sebo.models.Funcionario;
import com.sebo.models.Livro;
import com.sebo.service.ClienteService;
import com.sebo.service.CompraService;
import com.sebo.service.FuncionarioService;
import com.sebo.service.LivroService;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Exercita FXML, controles e handlers JavaFX; não é uma simulação do controlador. */
class BalcaoControllerFxTest {
    private static final String CPF = "529.982.247-25";

    @BeforeAll
    static void iniciarJavaFx() throws Exception {
        CountDownLatch inicializado = new CountDownLatch(1);
        try {
            Platform.startup(inicializado::countDown);
        } catch (IllegalStateException jaInicializado) {
            inicializado.countDown();
        }
        assertTrue(inicializado.await(10, TimeUnit.SECONDS), "JavaFX não iniciou no Windows de teste");
        Platform.setImplicitExit(false);
    }

    @AfterAll
    static void encerrarJavaFx() {
        Platform.exit();
    }

    @Test
    void pixAprovadoBaixaSomenteExemplarSelecionadoEEmiteReciboSemCpf() throws Exception {
        executarNaThreadFx(() -> {
            Harness h = criarTela();
            prepararClienteEExemplar(h, 0, MeioPagamento.PIX);
            Button comprovante = h.botao("comprovanteBotao");
            assertTrue(comprovante.isDisabled());

            h.botao("iniciarVendaBotao").fire();
            assertEquals("35,00", h.rotulo("vendaAtual").getText().contains("R$ 35,00")
                    ? "35,00" : "valor total ausente em formato pt-BR");
            assertFalse(h.botao("pixAprovadoBotao").isDisabled());
            assertFalse(h.botao("pixRecusadoBotao").isDisabled());
            assertFalse(h.botao("cancelarVendaBotao").isDisabled());
            assertTrue(comprovante.isDisabled());

            h.botao("pixAprovadoBotao").fire();
            assertTrue(h.rotulo("vendaAtual").getText().contains("PAGA"));
            assertFalse(comprovante.isDisabled());
            h.botao("comprovanteBotao").fire();
            String recibo = h.area("recibo").getText();
            assertTrue(recibo.contains("R$ 35,00"), recibo);
            assertFalse(recibo.contains(CPF), recibo);
            assertTrue(recibo.contains("Exemplar: " + h.primeiro.getId()), recibo);
            assertFalse(h.balcao.consultarCatalogo("Dom Casmurro").get(0).isDisponivel());
            assertTrue(h.balcao.consultarCatalogo("Dom Casmurro").get(1).isDisponivel());
            return null;
        });
    }

    @Test
    void pixRecusadoMantemPendenciaEControladorImpedeSegundaVenda() throws Exception {
        executarNaThreadFx(() -> {
            Harness h = criarTela();
            prepararClienteEExemplar(h, 0, MeioPagamento.PIX);
            h.botao("iniciarVendaBotao").fire();
            String resumoOriginal = h.rotulo("vendaAtual").getText();
            UUIDHelper idOriginal = new UUIDHelper(resumoOriginal);

            h.botao("pixRecusadoBotao").fire();
            assertTrue(h.rotulo("vendaAtual").getText().contains("PENDENTE"));
            assertFalse(h.botao("pixAprovadoBotao").isDisabled(), "a nova tentativa de Pix deve continuar habilitada");
            assertTrue(h.botao("comprovanteBotao").isDisabled());

            h.catalogo().getSelectionModel().select(1);
            assertTrue(h.botao("iniciarVendaBotao").isDisabled());
            invocarHandler(h.controlador, "iniciarVenda");
            assertEquals(idOriginal.valor, h.rotulo("vendaAtual").getText().replaceAll("^Venda ([0-9a-f-]+).*$", "$1"));
            assertTrue(h.balcao.consultarCatalogo("Dom Casmurro").get(1).isDisponivel());

            h.botao("pixAprovadoBotao").fire();
            assertTrue(h.rotulo("vendaAtual").getText().contains("PAGA"));
            assertFalse(h.balcao.consultarCatalogo("Dom Casmurro").get(0).isDisponivel());
            assertTrue(h.balcao.consultarCatalogo("Dom Casmurro").get(1).isDisponivel());
            return null;
        });
    }

    @Test
    void dinheiroAceitaVirgulaEPontoRejeitaFormatoAmbiguoEPermiteNovaTentativa() throws Exception {
        executarNaThreadFx(() -> {
            Harness h = criarTela();
            prepararClienteEExemplar(h, 1, MeioPagamento.DINHEIRO);
            h.botao("iniciarVendaBotao").fire();
            assertTrue(h.botao("pixAprovadoBotao").isDisabled());
            assertTrue(h.botao("pixRecusadoBotao").isDisabled());
            assertFalse(h.botao("dinheiroBotao").isDisabled());
            assertTrue(h.meioPagamento().isDisabled(), "meio da venda fica congelado durante a pendência");

            h.dinheiro().setText("35,001");
            h.botao("dinheiroBotao").fire();
            h.dinheiro().setText("1.234,56");
            h.botao("dinheiroBotao").fire();
            h.dinheiro().setText("-19,90");
            h.botao("dinheiroBotao").fire();
            assertTrue(h.rotulo("vendaAtual").getText().contains("PENDENTE"));
            assertTrue(h.balcao.consultarCatalogo("Dom Casmurro").get(1).isDisponivel());

            h.dinheiro().setText("19,89");
            h.botao("dinheiroBotao").fire();
            assertTrue(h.rotulo("vendaAtual").getText().contains("PENDENTE"));
            assertTrue(h.balcao.consultarCatalogo("Dom Casmurro").get(1).isDisponivel());

            h.dinheiro().setText("19.90");
            h.botao("dinheiroBotao").fire();
            assertTrue(h.rotulo("vendaAtual").getText().contains("PAGA"));
            assertFalse(h.balcao.consultarCatalogo("Dom Casmurro").get(1).isDisponivel());
            h.botao("comprovanteBotao").fire();
            assertTrue(h.area("recibo").getText().contains("R$ 19,90"));
            return null;
        });
    }

    @Test
    void cancelamentoLiberaExemplarEPermiteNovaVenda() throws Exception {
        executarNaThreadFx(() -> {
            Harness h = criarTela();
            prepararClienteEExemplar(h, 0, MeioPagamento.PIX);
            h.botao("iniciarVendaBotao").fire();
            h.botao("cancelarVendaBotao").fire();
            assertTrue(h.rotulo("vendaAtual").getText().contains("CANCELADA"));
            assertTrue(h.balcao.consultarCatalogo("Dom Casmurro").get(0).isDisponivel());
            assertTrue(h.botao("comprovanteBotao").isDisabled());
            assertTrue(h.botao("pixAprovadoBotao").isDisabled());

            h.catalogo().getSelectionModel().select(0);
            assertFalse(h.botao("iniciarVendaBotao").isDisabled());
            h.botao("iniciarVendaBotao").fire();
            assertTrue(h.rotulo("vendaAtual").getText().contains("PENDENTE"));
            return null;
        });
    }

    @Test
    void mudarClienteNoComboExigeNovaConfirmacaoAntesDaVenda() throws Exception {
        executarNaThreadFx(() -> {
            Harness h = criarTela();
            prepararClienteEExemplar(h, 0, MeioPagamento.PIX);
            assertFalse(h.botao("iniciarVendaBotao").isDisabled());

            h.cliente().setValue("Segundo Cliente Demo");
            assertTrue(h.botao("iniciarVendaBotao").isDisabled());
            assertTrue(h.rotulo("clienteSelecionado").getText().contains("Confirme o cliente novamente"));

            h.botao("selecionarClienteBotao").fire();
            assertFalse(h.botao("iniciarVendaBotao").isDisabled());
            h.botao("iniciarVendaBotao").fire();
            assertTrue(h.rotulo("vendaAtual").getText().contains("PENDENTE"));
            return null;
        });
    }

    @Test
    void parserAceitaDecimalNosDoisFormatosESemAgrupamentoOuFracaoDeCentavo() {
        assertEquals(new BigDecimal("35.00"), BalcaoController.parsearDinheiro("35,00"));
        assertEquals(new BigDecimal("35.00"), BalcaoController.parsearDinheiro("35.00"));
        assertEquals(new BigDecimal("35.00"), BalcaoController.parsearDinheiro("35"));
        assertThrows(IllegalArgumentException.class, () -> BalcaoController.parsearDinheiro("1.234,56"));
        assertThrows(IllegalArgumentException.class, () -> BalcaoController.parsearDinheiro("1,234.56"));
        assertThrows(IllegalArgumentException.class, () -> BalcaoController.parsearDinheiro("-35,00"));
        assertThrows(IllegalArgumentException.class, () -> BalcaoController.parsearDinheiro("0"));
        assertThrows(IllegalArgumentException.class, () -> BalcaoController.parsearDinheiro("35,001"));
        assertThrows(IllegalArgumentException.class, () -> BalcaoController.parsearDinheiro("35.001"));
    }

    private static void prepararClienteEExemplar(Harness h, int indiceExemplar, MeioPagamento meio) {
        h.cliente().setValue("Cliente Demo");
        h.botao("selecionarClienteBotao").fire();
        h.catalogo().getSelectionModel().select(indiceExemplar);
        h.meioPagamento().setValue(meio);
    }

    private static Harness criarTela() throws Exception {
        FuncionarioService funcionarios = new FuncionarioService();
        Funcionario atendente = new Funcionario("Atendente Demo", "11144477735", "Caixa local");
        funcionarios.adicionarFuncionario(atendente);
        LivroService livros = new LivroService(funcionarios);
        Livro primeiro = new Livro("Dom Casmurro", 1899, "Machado de Assis", "Bom", atendente.getCodigo(), new BigDecimal("35.00"));
        Livro segundo = new Livro("Dom Casmurro", 1899, "Machado de Assis", "Regular", atendente.getCodigo(), new BigDecimal("19.90"));
        livros.adicionarLivro(primeiro);
        livros.adicionarLivro(segundo);
        ClienteService clientes = new ClienteService();
        clientes.cadastrarCliente(new Cliente("Cliente Demo", CPF, "cliente@example.test", null));
        clientes.cadastrarCliente(new Cliente("Segundo Cliente Demo", "111.444.777-35", "segundo@example.test", null));
        BalcaoService balcao = new BalcaoService(livros, clientes, new CompraService(clientes, livros), Clock.systemUTC());
        Map<String, String> opcoes = new LinkedHashMap<>();
        opcoes.put("Cliente Demo", CPF);
        opcoes.put("Segundo Cliente Demo", "111.444.777-35");

        FXMLLoader loader = new FXMLLoader(BalcaoDesktopApp.class.getResource("balcao.fxml"));
        BalcaoController[] controlador = new BalcaoController[1];
        loader.setControllerFactory(tipo -> {
            if (tipo == BalcaoController.class) {
                controlador[0] = new BalcaoController(balcao, opcoes);
                return controlador[0];
            }
            throw new IllegalArgumentException("Controlador inesperado: " + tipo.getName());
        });
        Parent raiz = loader.load();
        return new Harness(loader.getNamespace(), controlador[0], balcao, primeiro, segundo, raiz);
    }

    private static void invocarHandler(BalcaoController controlador, String nome) throws Exception {
        Method handler = BalcaoController.class.getDeclaredMethod(nome);
        handler.setAccessible(true);
        try {
            handler.invoke(controlador);
        } catch (InvocationTargetException erro) {
            Throwable causa = erro.getCause();
            if (causa instanceof Exception) {
                throw (Exception) causa;
            }
            throw erro;
        }
    }

    private static <T> T executarNaThreadFx(Callable<T> tarefa) throws Exception {
        FutureTask<T> future = new FutureTask<>(tarefa);
        Platform.runLater(future);
        return future.get(10, TimeUnit.SECONDS);
    }

    private static final class UUIDHelper {
        private final String valor;
        private UUIDHelper(String resumo) {
            this.valor = resumo.replaceAll("^Venda ([0-9a-f-]+).*$", "$1");
        }
    }

    private static final class Harness {
        private final Map<String, Object> controles;
        private final BalcaoController controlador;
        private final BalcaoService balcao;
        private final Livro primeiro;
        private final Livro segundo;
        @SuppressWarnings("unused") private final Parent raiz;

        private Harness(Map<String, Object> controles, BalcaoController controlador, BalcaoService balcao,
                        Livro primeiro, Livro segundo, Parent raiz) {
            this.controles = controles;
            this.controlador = controlador;
            this.balcao = balcao;
            this.primeiro = primeiro;
            this.segundo = segundo;
            this.raiz = raiz;
        }
        private Button botao(String id) { return (Button) controles.get(id); }
        @SuppressWarnings("unchecked") private TableView<ItemCatalogo> catalogo() { return (TableView<ItemCatalogo>) controles.get("catalogoTabela"); }
        @SuppressWarnings("unchecked") private ComboBox<String> cliente() { return (ComboBox<String>) controles.get("clienteCombo"); }
        @SuppressWarnings("unchecked") private ComboBox<MeioPagamento> meioPagamento() { return (ComboBox<MeioPagamento>) controles.get("meioPagamentoCombo"); }
        private TextField dinheiro() { return (TextField) controles.get("dinheiroRecebido"); }
        private Label rotulo(String id) { return (Label) controles.get(id); }
        private TextArea area(String id) { return (TextArea) controles.get(id); }
    }
}

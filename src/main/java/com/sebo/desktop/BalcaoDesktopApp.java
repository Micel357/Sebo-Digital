package com.sebo.desktop;

import com.sebo.application.BalcaoService;
import com.sebo.models.Cliente;
import com.sebo.models.Funcionario;
import com.sebo.models.Livro;
import com.sebo.service.ClienteService;
import com.sebo.service.CompraService;
import com.sebo.service.FuncionarioService;
import com.sebo.service.LivroService;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/** Janela de demonstração local do balcão, composta sobre os casos de uso da 12.2. */
public final class BalcaoDesktopApp extends Application {
    private static final String CPF_DEMO_ANA = "529.982.247-25";
    private static final String CPF_DEMO_BRUNO = "111.444.777-35";

    @Override
    public void start(Stage stage) throws Exception {
        Demo demo = criarDemo();
        FXMLLoader loader = new FXMLLoader(BalcaoDesktopApp.class.getResource("balcao.fxml"));
        loader.setControllerFactory(tipo -> {
            if (tipo == BalcaoController.class) {
                return new BalcaoController(demo.balcao, demo.clientes);
            }
            throw new IllegalArgumentException("Controlador JavaFX não reconhecido: " + tipo.getName());
        });

        Parent raiz = loader.load();
        Scene cena = new Scene(raiz, 1120, 760);
        cena.getStylesheets().add(BalcaoDesktopApp.class.getResource("balcao.css").toExternalForm());
        stage.setTitle("Sebo Digital | Balcão local v1.2.0");
        stage.setMinWidth(980);
        stage.setMinHeight(680);
        stage.setScene(cena);
        stage.show();
    }

    private static Demo criarDemo() throws Exception {
        FuncionarioService funcionarios = new FuncionarioService();
        Funcionario atendente = new Funcionario("Atendente de demonstração", "11144477735", "Caixa local");
        funcionarios.adicionarFuncionario(atendente);

        LivroService livros = new LivroService(funcionarios);
        livros.adicionarLivro(new Livro("Dom Casmurro", 1899, "Machado de Assis", "Bom",
                atendente.getCodigo(), new BigDecimal("35.00")));
        livros.adicionarLivro(new Livro("Dom Casmurro", 1899, "Machado de Assis", "Regular",
                atendente.getCodigo(), new BigDecimal("19.90")));
        livros.adicionarLivro(new Livro("O Cortiço", 1890, "Aluísio Azevedo", "Bom",
                atendente.getCodigo(), new BigDecimal("24.50")));

        ClienteService clientes = new ClienteService();
        clientes.cadastrarCliente(new Cliente("Ana Demonstração", CPF_DEMO_ANA,
                "ana.demo@example.test", "81900000001"));
        clientes.cadastrarCliente(new Cliente("Bruno Demonstração", CPF_DEMO_BRUNO,
                "bruno.demo@example.test", "81900000002"));

        Map<String, String> opcoesCliente = new LinkedHashMap<>();
        opcoesCliente.put("Ana Demonstração", CPF_DEMO_ANA);
        opcoesCliente.put("Bruno Demonstração", CPF_DEMO_BRUNO);
        BalcaoService balcao = new BalcaoService(livros, clientes, new CompraService(clientes, livros), Clock.systemDefaultZone());
        return new Demo(balcao, opcoesCliente);
    }

    public static void main(String[] args) {
        launch(args);
    }

    private static final class Demo {
        private final BalcaoService balcao;
        private final Map<String, String> clientes;

        private Demo(BalcaoService balcao, Map<String, String> clientes) {
            this.balcao = balcao;
            this.clientes = clientes;
        }
    }
}

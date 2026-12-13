package com.sebo.caixavoz;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sebo.caixavoz.catalogo.CatalogoLivros;
import com.sebo.caixavoz.despesa.DespesaComando;
import com.sebo.caixavoz.despesa.CategoriaDespesa;
import com.sebo.caixavoz.voice.AudioSynthesizer;
import com.sebo.caixavoz.voice.AudioTranscriber;
import com.sebo.caixavoz.voice.RegisterExpenseTool;
import com.sebo.caixavoz.voice.VoiceAssistant;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.ai.audio.transcription.TranscriptionModel;
import org.springframework.ai.audio.tts.TextToSpeechModel;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.ConfigurableApplicationContext;

class ProfileConfigDataBootstrapTest {
    private static final byte[] FAKE_MP3 = "ID3-local-test".getBytes(StandardCharsets.US_ASCII);

    @Test
    void perfilRealCarregaConfigDataEUsaSomenteModelosLocaisSimulados() throws Exception {
        try (LocalOpenAiStub stub = new LocalOpenAiStub();
                ConfigurableApplicationContext context = start("--spring.profiles.active=real", stub.baseUrl())) {
            assertTrue(List.of(context.getEnvironment().getActiveProfiles()).contains("real"));
            assertFalse(List.of(context.getEnvironment().getActiveProfiles()).contains("demo"));
            assertEquals("openai", context.getEnvironment().getProperty("spring.ai.model.chat"));
            assertEquals("openai", context.getEnvironment().getProperty("spring.ai.model.audio.transcription"));
            assertEquals("openai", context.getEnvironment().getProperty("spring.ai.model.audio.speech"));
            assertEquals("127.0.0.1", context.getEnvironment().getProperty("server.address"));

            assertNotNull(context.getBean(TranscriptionModel.class));
            assertNotNull(context.getBean(ChatModel.class));
            assertNotNull(context.getBean(TextToSpeechModel.class));
            assertEquals(2, context.getBean(CatalogoLivros.class).buscarTodosPorTitulo("Dom Casmurro").size());
            AudioTranscriber transcriber = context.getBean(AudioTranscriber.class);
            VoiceAssistant assistant = context.getBean(VoiceAssistant.class);
            AudioSynthesizer synthesizer = context.getBean(AudioSynthesizer.class);

            assertEquals("Gastei R$ 18 com embalagens", transcriber.transcrever(new byte[] {1, 2, 3}));
            RegisterExpenseTool expenseTool = new RegisterExpenseTool("profile-test-idempotency-key",
                    new DespesaComando("embalagens fictícias", CategoriaDespesa.EMBALAGENS, 1800));
            assertEquals("resposta local", assistant.responder("comando fictício", List.of(expenseTool)));
            RegisterExpenseTool.Proposta proposal = expenseTool.confirmarAposRetornoNormal().orElseThrow();
            assertEquals("profile-test-idempotency-key", proposal.idempotencyKey());
            assertEquals(1800, proposal.command().valorCentavos());
            assertEquals(2, stub.chatCalls.get());
            assertArrayEquals(FAKE_MP3, synthesizer.sintetizarMp3("resposta local"));
            assertTrue(stub.paths.containsAll(List.of(
                    "/v1/audio/transcriptions", "/v1/chat/completions", "/v1/audio/speech")));
        }
    }

    @Test
    void perfilPadraoCarregaDemoSemModelosOpenAi() {
        try (ConfigurableApplicationContext context = start("--spring.profiles.active=", "http://127.0.0.1:1")) {
            assertArrayEquals(new String[0], context.getEnvironment().getActiveProfiles());
            assertTrue(List.of(context.getEnvironment().getDefaultProfiles()).contains("demo"));
            assertEquals("none", context.getEnvironment().getProperty("spring.ai.model.chat"));
            assertEquals("none", context.getEnvironment().getProperty("spring.ai.model.audio.transcription"));
            assertEquals("none", context.getEnvironment().getProperty("spring.ai.model.audio.speech"));
            assertTrue(context.getBeansOfType(TranscriptionModel.class).isEmpty());
            assertTrue(context.getBeansOfType(ChatModel.class).isEmpty());
            assertTrue(context.getBeansOfType(TextToSpeechModel.class).isEmpty());
            assertNotNull(context.getBean(AudioTranscriber.class));
            assertNotNull(context.getBean(VoiceAssistant.class));
            assertNotNull(context.getBean(AudioSynthesizer.class));
        }
    }

    private ConfigurableApplicationContext start(String profileArgument, String aiBaseUrl) {
        SpringApplication application = new SpringApplication(CaixaPorVozApplication.class);
        application.setBannerMode(Banner.Mode.OFF);
        application.setWebApplicationType(WebApplicationType.NONE);
        application.setLogStartupInfo(false);
        return application.run(
                profileArgument,
                "--server.port=0",
                "--spring.datasource.url=jdbc:h2:mem:profile-" + java.util.UUID.randomUUID()
                        + ";MODE=MySQL;DB_CLOSE_DELAY=-1",
                "--spring.datasource.username=sa",
                "--spring.datasource.password=",
                "--spring.datasource.driver-class-name=org.h2.Driver",
                "--spring.jpa.hibernate.ddl-auto=create-drop",
                "--spring.sql.init.mode=never",
                "--spring.ai.openai.api-key=profile-test-only",
                "--spring.ai.openai.base-url=" + aiBaseUrl);
    }

    private static final class LocalOpenAiStub implements AutoCloseable {
        private static final String CHAT_TOOL_CALL_RESPONSE = """
            {"id":"chatcmpl-local-tool","object":"chat.completion","created":1,"model":"gpt-4o-mini",
             "choices":[{"index":0,"message":{"role":"assistant","content":null,"tool_calls":[
               {"id":"call-local-tool","type":"function","function":{"name":"solicitarRegistroDespesa","arguments":"{}"}}
             ]},"finish_reason":"tool_calls"}],
             "usage":{"prompt_tokens":1,"completion_tokens":1,"total_tokens":2}}
            """;
    private static final String CHAT_RESPONSE = "{\"id\":\"chatcmpl-local\",\"object\":\"chat.completion\","
                + "\"created\":1,\"model\":\"gpt-4o-mini\",\"choices\":[{\"index\":0,"
                + "\"message\":{\"role\":\"assistant\",\"content\":\"resposta local\"},"
                + "\"finish_reason\":\"stop\"}],\"usage\":{\"prompt_tokens\":1,"
                + "\"completion_tokens\":1,\"total_tokens\":2}}";
        private final HttpServer server;
        private final List<String> paths = new CopyOnWriteArrayList<>();
        private final AtomicInteger chatCalls = new AtomicInteger();

        private LocalOpenAiStub() throws IOException {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                String path = exchange.getRequestURI().getPath();
                paths.add(path);
                byte[] body;
                String contentType;
                if ("/v1/audio/transcriptions".equals(path)) {
                    body = "Gastei R$ 18 com embalagens"
                            .getBytes(StandardCharsets.UTF_8);
                    contentType = "text/plain";
                } else if ("/v1/chat/completions".equals(path)) {
                    body = (chatCalls.incrementAndGet() == 1 ? CHAT_TOOL_CALL_RESPONSE : CHAT_RESPONSE)
                            .getBytes(StandardCharsets.UTF_8);
                    contentType = "application/json";
                } else if ("/v1/audio/speech".equals(path)) {
                    body = FAKE_MP3;
                    contentType = "audio/mpeg";
                } else {
                    body = new byte[0];
                    contentType = "text/plain";
                }
                exchange.getResponseHeaders().set("Content-Type", contentType);
                exchange.sendResponseHeaders(path.startsWith("/v1/") ? 200 : 404, body.length);
                try (var response = exchange.getResponseBody()) {
                    response.write(body);
                }
            });
            server.start();
        }

        private String baseUrl() {
            return "http://127.0.0.1:" + server.getAddress().getPort();
        }

        @Override
        public void close() {
            server.stop(0);
        }
    }
}

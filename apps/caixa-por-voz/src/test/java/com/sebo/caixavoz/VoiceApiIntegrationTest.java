package com.sebo.caixavoz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.sebo.caixavoz.persistence.DespesaJpaRepository;
import com.sebo.caixavoz.catalogo.CatalogoConsultaTool;
import com.sebo.caixavoz.voice.AudioSynthesizer;
import com.sebo.caixavoz.voice.AudioTranscriber;
import com.sebo.caixavoz.voice.RegisterExpenseTool;
import com.sebo.caixavoz.voice.VoiceAssistant;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "caixa.voice.timeout-seconds=1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(VoiceApiIntegrationTest.FakeAdaptersConfiguration.class)
class VoiceApiIntegrationTest {
    private static final String VALID_EXPENSE = "Gastei R$ 18 com embalagens";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private DespesaJpaRepository repository;
    @Autowired private FakeAdapters fakes;
    @Value("${local.server.port}") private int localServerPort;

    @BeforeEach
    void reset() {
        repository.deleteAll();
        fakes.reset();
    }

    @Test
    void restRegistraCentavosEConsultaPelaCategoria() throws Exception {
        mvc.perform(post("/api/despesas")
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expenseJson("Embalagens", 1800)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.valorCentavos").value(1800))
                .andExpect(jsonPath("$.categoria").value("EMBALAGENS"));

        mvc.perform(get("/api/despesas").param("categoria", "embalagens"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].valorCentavos").value(1800));
        assertEquals(1, repository.count());
    }

    @Test
    void rejeitaChaveAusenteCamposInvalidosEFracaoDeCentavo() throws Exception {
        mvc.perform(post("/api/despesas").contentType(MediaType.APPLICATION_JSON)
                        .content(expenseJson("Embalagens", 1800)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CHAVE_IDEMPOTENCIA_INVALIDA"));

        mvc.perform(post("/api/despesas").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(expenseJson("Embalagens", 0)))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(post("/api/despesas").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(expenseJson("Embalagens", -1)))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(post("/api/despesas").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(expenseJson("Embalagens", 5_000_001)))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(post("/api/despesas").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"descricao\":\"caixas\",\"categoria\":\"EMBALAGENS\",\"valorCentavos\":\"10.5\"}"))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(post("/api/despesas").header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"descricao\":\" \",\"categoria\":\"EMBALAGENS\",\"valorCentavos\":100}"))
                .andExpect(status().isBadRequest());
        assertEquals(0, repository.count());
    }

    @Test
    void replayRetornaMesmoReciboEReusoComDadosDiferentesConflita() throws Exception {
        String key = UUID.randomUUID().toString();
        MvcResult first = postExpense(key, "Embalagens", 1800, 201);
        MvcResult replay = postExpense(key, "Embalagens", 1800, 200);
        JsonNode firstJson = objectMapper.readTree(first.getResponse().getContentAsString());
        JsonNode replayJson = objectMapper.readTree(replay.getResponse().getContentAsString());
        assertEquals(firstJson.get("id").asText(), replayJson.get("id").asText());
        assertTrue(replayJson.get("reaproveitada").asBoolean());
        assertEquals(firstJson.get("registradaEm").asText(), replayJson.get("registradaEm").asText());
        assertEquals(0, repository.findByRequestKey(key).orElseThrow().getCreatedAt().getNano() % 1000);

        mvc.perform(post("/api/despesas").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(expenseJson("Embalagens", 1900)))
                .andExpect(status().isConflict());
        assertEquals(1, repository.count());
    }

    @Test
    void repeticaoConcorrenteDaMesmaRequisicaoGravaUmaLinha() {
        String key = UUID.randomUUID().toString();
        List<CompletableFuture<Integer>> calls = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            calls.add(CompletableFuture.supplyAsync(() -> {
                try {
                    return postExpense(key, "Embalagens", 1800, 201, 200).getResponse().getStatus();
                } catch (Exception e) {
                    throw new CompletionException(e);
                }
            }));
        }
        calls.forEach(CompletableFuture::join);
        assertEquals(1, repository.count());
    }

    @Test
    void multipartDeVozRegistraOsCentavosEConsultaRestConfirmaPersistencia() throws Exception {
        MvcResult result = postVoice(UUID.randomUUID().toString(), wav(), "audio/wav");
        assertEquals(200, result.getResponse().getStatus());
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals("REGISTERED", response.get("status").asText());
        assertEquals(1800, response.get("valorCentavos").asLong());
        assertEquals("AVAILABLE", response.get("audioStatus").asText());
        assertEquals(1, fakes.toolCalls.get());

        mvc.perform(get("/api/despesas").param("categoria", "EMBALAGENS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].valorCentavos").value(1800));
        assertEquals(1, repository.count());
    }

    @Test
    void repeticaoDeVozRecuperaReciboSemNovaChamadaAoChatEConflitaSeDadosMudarem() throws Exception {
        String key = UUID.randomUUID().toString();
        JsonNode first = objectMapper.readTree(postVoice(key, wav(), "audio/wav")
                .getResponse().getContentAsString());
        assertEquals("REGISTERED", first.get("status").asText());
        assertEquals(1, fakes.assistantCalls.get());

        fakes.skipExpenseToolProposal.set(true);
        JsonNode replay = objectMapper.readTree(postVoice(key, wav(), "audio/wav")
                .getResponse().getContentAsString());
        assertEquals("REGISTERED", replay.get("status").asText());
        assertEquals(first.get("despesaId").asText(), replay.get("despesaId").asText());
        assertEquals(1, fakes.assistantCalls.get());
        assertEquals(1, fakes.toolCalls.get());

        fakes.transcription = "Gastei R$ 19 com embalagens";
        MvcResult conflict = postVoice(key, wav(), "audio/wav");
        assertEquals(409, conflict.getResponse().getStatus());
        assertEquals(1, fakes.assistantCalls.get());
        assertEquals(1, repository.count());
    }

    @Test
    void repeticaoDaToolNaMesmaChamadaGeraUmaGravacao() throws Exception {
        fakes.repeatToolProposal.set(true);

        MvcResult result = postVoice(UUID.randomUUID().toString(), wav(), "audio/wav");

        assertEquals(200, result.getResponse().getStatus());
        assertEquals(2, fakes.toolCalls.get());
        assertEquals(1, repository.count());
    }

    @Test
    void timeoutDescartaPropostaTardiaEReenvioComMesmaChavePersisteUmaVez() throws Exception {
        String key = UUID.randomUUID().toString();
        fakes.ignoreAssistantInterruption.set(true);

        MvcResult timeout;
        try {
            timeout = postVoice(key, wav(), "audio/wav");
            assertEquals(502, timeout.getResponse().getStatus());
            assertTrue(timeout.getResponse().getContentAsString().contains("ASSISTANT_FAILED"));
        } finally {
            fakes.releaseLateToolCallback.countDown();
        }
        assertTrue(fakes.lateToolCallbackFinished.await(2, TimeUnit.SECONDS));
        assertTrue(fakes.lateToolResponse.contains("PROPOSTA_EXPIRADA"));
        assertEquals(0, repository.count());

        fakes.ignoreAssistantInterruption.set(false);
        MvcResult retry = postVoice(key, wav(), "audio/wav");
        assertEquals(200, retry.getResponse().getStatus());
        assertEquals(1, repository.count());
    }

    @Test
    void corridaDePedidosDeVozComMesmaChaveRetornaUmReciboCanonico() {
        String key = UUID.randomUUID().toString();
        List<CompletableFuture<String>> calls = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            calls.add(CompletableFuture.supplyAsync(() -> {
                try {
                    MvcResult result = postVoice(key, wav(), "audio/wav");
                    assertEquals(200, result.getResponse().getStatus());
                    return objectMapper.readTree(result.getResponse().getContentAsString())
                            .get("despesaId").asText();
                } catch (Exception e) {
                    throw new CompletionException(e);
                }
            }));
        }

        List<String> ids = calls.stream().map(CompletableFuture::join).toList();
        assertEquals(1, ids.stream().distinct().count());
        assertEquals(1, repository.count());
    }

    @Test
    void multipartRealHttpEmLoopbackGravaEGetConfirmaORecibo() throws Exception {
        String boundary = "----caixa-" + UUID.randomUUID();
        byte[] audio = wav();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write(("--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"audio\"; filename=\"pedido.wav\"\r\n"
                + "Content-Type: audio/wav\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        body.write(audio);
        body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpURLConnection voice = (HttpURLConnection) new URL(
                "http://127.0.0.1:" + localServerPort + "/api/voz").openConnection();
        voice.setRequestMethod("POST");
        voice.setDoOutput(true);
        voice.setConnectTimeout(3000);
        voice.setReadTimeout(5000);
        voice.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
        voice.setRequestProperty("Idempotency-Key", UUID.randomUUID().toString());
        voice.setFixedLengthStreamingMode(body.size());
        try (var output = voice.getOutputStream()) {
            body.writeTo(output);
        }
        assertEquals(200, voice.getResponseCode());
        JsonNode receipt;
        try (InputStream input = voice.getInputStream()) {
            receipt = objectMapper.readTree(input);
        }
        assertEquals("REGISTERED", receipt.get("status").asText());
        assertEquals(1800, receipt.get("valorCentavos").asLong());
        voice.disconnect();

        HttpURLConnection history = (HttpURLConnection) new URL(
                "http://127.0.0.1:" + localServerPort + "/api/despesas?categoria=EMBALAGENS")
                .openConnection();
        assertEquals(200, history.getResponseCode());
        try (InputStream input = history.getInputStream()) {
            assertEquals(1800, objectMapper.readTree(input).get(0).get("valorCentavos").asLong());
        }
        history.disconnect();
        assertEquals(1, repository.count());
    }

    @Test
    void fraseAmbiguaNaoGravaEFalhaDeTranscricaoTemErroDiferenciado() throws Exception {
        fakes.transcription = "Gastei R$ 18 com embalagens e transporte";
        MvcResult ambiguous = postVoice(UUID.randomUUID().toString(), wav(), "audio/wav");
        JsonNode response = objectMapper.readTree(ambiguous.getResponse().getContentAsString());
        assertEquals("NEEDS_CLARIFICATION", response.get("status").asText());
        assertEquals(0, repository.count());
        assertEquals(0, fakes.toolCalls.get());

        fakes.transcriptionFailure.set(true);
        MvcResult transcriptionError = postVoice(UUID.randomUUID().toString(), wav(), "audio/wav");
        assertEquals(502, transcriptionError.getResponse().getStatus());
        assertTrue(transcriptionError.getResponse().getContentAsString().contains("TRANSCRIPTION_FAILED"));
        // A transcription exception has its own machine-readable API error and no persistence.
        assertEquals(0, repository.count());
    }

    @Test
    void decimalPtBrVaiParaCentavosEValorPorExtensoPedeEsclarecimento() throws Exception {
        fakes.transcription = "Gastei R$ 18,50 com embalagens";
        JsonNode decimal = objectMapper.readTree(postVoice(UUID.randomUUID().toString(), wav(), "audio/wav")
                .getResponse().getContentAsString());
        assertEquals("REGISTERED", decimal.get("status").asText());
        assertEquals(1850, decimal.get("valorCentavos").asLong());
        assertEquals(1, repository.count());

        int toolCallsBeforeWords = fakes.toolCalls.get();
        fakes.transcription = "Gastei dezoito reais com embalagens";
        JsonNode writtenOutAmount = objectMapper.readTree(postVoice(UUID.randomUUID().toString(), wav(), "audio/wav")
                .getResponse().getContentAsString());
        assertEquals("NEEDS_CLARIFICATION", writtenOutAmount.get("status").asText());
        assertEquals(toolCallsBeforeWords, fakes.toolCalls.get());
        assertEquals(1, repository.count());
    }

    @Test
    void falhaTtsAposCommitDevolveIdEReplayNaoDuplica() throws Exception {
        String key = UUID.randomUUID().toString();
        fakes.synthesisFailure.set(true);
        JsonNode first = objectMapper.readTree(postVoice(key, wav(), "audio/wav")
                .getResponse().getContentAsString());
        assertEquals("REGISTERED", first.get("status").asText());
        assertEquals("UNAVAILABLE", first.get("audioStatus").asText());
        assertNotNull(first.get("despesaId").asText());
        assertTrue(first.get("texto").asText().contains("Não repita o lançamento"));
        assertEquals(1, repository.count());

        fakes.synthesisFailure.set(false);
        JsonNode replay = objectMapper.readTree(postVoice(key, wav(), "audio/wav")
                .getResponse().getContentAsString());
        assertEquals(first.get("despesaId").asText(), replay.get("despesaId").asText());
        assertEquals(1, repository.count());
    }

    @Test
    void reutilizarChaveVozComOutraDespesaRetornaConflitoSemSobrescrever() throws Exception {
        String key = UUID.randomUUID().toString();
        MvcResult first = postVoice(key, wav(), "audio/wav");
        assertEquals(200, first.getResponse().getStatus());
        assertEquals(1, repository.count());

        fakes.transcription = "Gastei R$ 19 com embalagens";
        MvcResult conflict = postVoice(key, wav(), "audio/wav");
        assertEquals(409, conflict.getResponse().getStatus());
        assertTrue(conflict.getResponse().getContentAsString().contains("CHAVE_IDEMPOTENCIA_REUTILIZADA"));
        assertEquals(1, repository.count());
    }

    @Test
    void rejeitaFormatoEwavMalformadoAntesDeChamarTranscricao() throws Exception {
        MvcResult wrongType = postVoice(UUID.randomUUID().toString(), wav(), "application/octet-stream");
        assertEquals(415, wrongType.getResponse().getStatus());
        assertEquals(0, fakes.transcriptionCalls.get());
        MvcResult malformed = postVoice(UUID.randomUUID().toString(), new byte[80], "audio/wav");
        assertEquals(422, malformed.getResponse().getStatus());
        assertEquals(0, fakes.transcriptionCalls.get());
        assertEquals(0, repository.count());
    }

    @Test
    void rejeitaDuracaoSuperiorQuandoByteRateWavFoiInflado() throws Exception {
        // PCM mono 8 kHz / 16-bit deveria ter 16.000 bytes/s; 61 s ocupa 976.000 bytes.
        // O cabeçalho anuncia 32.000 bytes/s para tentar fazer esse áudio parecer ter 30,5 s.
        byte[] forged = pcmWav(8000, 32_000, 976_000);
        MvcResult result = postVoice(UUID.randomUUID().toString(), forged, "audio/wav");

        assertEquals(0, fakes.transcriptionCalls.get());
        assertEquals(422, result.getResponse().getStatus());
        assertEquals(0, repository.count());
    }

    @Test
    void aceitaWavPcmExtensivelComMetadadosCoerentes() throws Exception {
        MvcResult result = postVoice(UUID.randomUUID().toString(), extensiblePcmWav(), "audio/wav");

        assertEquals(200, result.getResponse().getStatus());
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals("REGISTERED", response.get("status").asText());
        assertEquals(1, repository.count());
    }

    @Test
    void rejeitaCbSizeSubtipoEByteRateExtensivelInvalidosAntesDaTranscricao() throws Exception {
        List<byte[]> invalid = List.of(
                extensiblePcmWav(65_535, 16_000, 1, 32_000),
                extensiblePcmWav(21, 16_000, 1, 32_000),
                extensiblePcmWav(22, 16_000, 3, 32_000),
                extensiblePcmWav(22, 32_000, 1, 976_000),
                truncatedExtensiblePcmWav());

        for (byte[] wav : invalid) {
            MvcResult result = postVoice(UUID.randomUUID().toString(), wav, "audio/wav");
            assertEquals(422, result.getResponse().getStatus());
        }
        assertEquals(0, fakes.transcriptionCalls.get());
        assertEquals(0, repository.count());
    }

    @Test
    void rejeitaWavComFormatoQueNaoPermiteConferirDuracaoAntesDaTranscricao() throws Exception {
        byte[] unsupported = wavWithHeader(3, 8000, 1, 32_000, 2, 16, 976_000);
        MvcResult result = postVoice(UUID.randomUUID().toString(), unsupported, "audio/wav");

        assertEquals(0, fakes.transcriptionCalls.get());
        assertEquals(422, result.getResponse().getStatus());
        assertEquals(0, repository.count());
    }

    @Test
    void catalogoRestEVoiceToolRetornamOsDoisExemplaresSemCamposExtras() throws Exception {
        MvcResult lookup = mvc.perform(get("/api/catalogo").param("titulo", "Dom Casmurro"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode books = objectMapper.readTree(lookup.getResponse().getContentAsString());
        assertEquals(2, books.size());
        assertEquals(4, books.get(0).size());
        assertEquals("Dom Casmurro", books.get(0).get("titulo").asText());
        assertTrue(books.get(0).has("id"));
        assertTrue(books.get(0).has("autor"));
        assertTrue(books.get(0).has("estado"));

        fakes.transcription = "Quais exemplares de Dom Casmurro?";
        JsonNode voice = objectMapper.readTree(postVoice(UUID.randomUUID().toString(), wav(), "audio/wav")
                .getResponse().getContentAsString());
        assertEquals("CATALOG_RESULT", voice.get("status").asText());
        assertEquals(1, fakes.catalogToolCalls.get());
        assertTrue(voice.get("texto").asText().contains("ID 1"));
        assertTrue(voice.get("texto").asText().contains("ID 2"));
        assertFalse(voice.get("texto").asText().toLowerCase().contains("preço"));
        assertEquals(0, repository.count());
    }

    @Test
    void replayDeVozReaproveitaDespesaCriadaPeloRestComAmesmaChave() throws Exception {
        String key = UUID.randomUUID().toString();
        MvcResult rest = postExpenseWithDescription(key, "embalagens", "Embalagens", 1800);
        assertEquals(201, rest.getResponse().getStatus());
        JsonNode savedByRest = objectMapper.readTree(rest.getResponse().getContentAsString());
        int chamadasChatAntesDoReplay = fakes.assistantCalls.get();

        MvcResult voice = postVoice(key, wav(), "audio/wav");

        assertEquals(200, voice.getResponse().getStatus());
        JsonNode replayFromVoice = objectMapper.readTree(voice.getResponse().getContentAsString());
        assertEquals("REGISTERED", replayFromVoice.get("status").asText());
        assertEquals(savedByRest.get("id").asText(), replayFromVoice.get("despesaId").asText());
        assertEquals(chamadasChatAntesDoReplay, fakes.assistantCalls.get());
        assertEquals(0, fakes.toolCalls.get());
        assertEquals(1, repository.count());
    }

    @Test
    void restEvozConcorrentesComChaveIgualEComandosDiferentesGeramUmConflito() throws Exception {
        String key = UUID.randomUUID().toString();
        CountDownLatch prontos = new CountDownLatch(2);
        CountDownLatch iniciar = new CountDownLatch(1);

        CompletableFuture<MvcResult> restCall = CompletableFuture.supplyAsync(() -> {
            aguardarInicio(prontos, iniciar);
            try {
                return postExpenseWithDescription(key, "frete", "Transporte", 2100);
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        });
        CompletableFuture<MvcResult> voiceCall = CompletableFuture.supplyAsync(() -> {
            aguardarInicio(prontos, iniciar);
            try {
                return postVoice(key, wav(), "audio/wav");
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        });

        try {
            assertTrue(prontos.await(5, TimeUnit.SECONDS), "As duas rotas devem estar prontas para iniciar");
            iniciar.countDown();
            MvcResult rest = restCall.join();
            MvcResult voice = voiceCall.join();
            int statusRest = rest.getResponse().getStatus();
            int statusVoice = voice.getResponse().getStatus();
            assertTrue(statusRest == 201 || statusRest == 409, "status REST inesperado: " + statusRest);
            assertTrue(statusVoice == 200 || statusVoice == 409, "status de voz inesperado: " + statusVoice);
            assertEquals(1, (statusRest == 409 ? 1 : 0) + (statusVoice == 409 ? 1 : 0));
        } finally {
            iniciar.countDown();
        }

        assertEquals(1, repository.count());
        var registro = repository.findAll().get(0);
        boolean venceuRest = registro.getDescription().equals("frete")
                && registro.getAmountCents() == 2100;
        boolean venceuVoz = registro.getDescription().equals("embalagens")
                && registro.getAmountCents() == 1800;
        assertTrue(venceuRest || venceuVoz, "o registro deve corresponder integralmente a um dos comandos");
    }

    @Test
    void despesasIndependentesRegistradasEmParaleloMantemIdsECamposCorretos() throws Exception {
        String chaveEmbalagens = UUID.randomUUID().toString();
        String chaveTransporte = UUID.randomUUID().toString();
        CountDownLatch prontos = new CountDownLatch(2);
        CountDownLatch iniciar = new CountDownLatch(1);

        CompletableFuture<MvcResult> embalagensCall = CompletableFuture.supplyAsync(() -> {
            aguardarInicio(prontos, iniciar);
            try {
                return postExpenseWithDescription(chaveEmbalagens, "papel bolha", "Embalagens", 1800);
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        });
        CompletableFuture<MvcResult> transporteCall = CompletableFuture.supplyAsync(() -> {
            aguardarInicio(prontos, iniciar);
            try {
                return postExpenseWithDescription(chaveTransporte, "frete", "Transporte", 2300);
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        });

        try {
            assertTrue(prontos.await(5, TimeUnit.SECONDS), "As duas rotas devem estar prontas para iniciar");
            iniciar.countDown();
            assertEquals(201, embalagensCall.join().getResponse().getStatus());
            assertEquals(201, transporteCall.join().getResponse().getStatus());
        } finally {
            iniciar.countDown();
        }

        JsonNode all = objectMapper.readTree(mvc.perform(get("/api/despesas"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(2, all.size());
        Map<String, String> dadosPorDescricao = new HashMap<>();
        for (JsonNode item : all) {
            dadosPorDescricao.put(item.get("descricao").asText(),
                    item.get("categoria").asText() + ":" + item.get("valorCentavos").asLong());
        }
        assertEquals("EMBALAGENS:1800", dadosPorDescricao.get("papel bolha"));
        assertEquals("TRANSPORTE:2300", dadosPorDescricao.get("frete"));
        assertEquals(2, dadosPorDescricao.size());
        assertEquals(2, repository.count());
    }

    @Test
    void transcricaoComDoisValoresPedeEsclarecimentoSemChamarAssistente() throws Exception {
        fakes.transcription = "Gastei R$ 18 e R$ 20 com embalagens";

        MvcResult result = postVoice(UUID.randomUUID().toString(), wav(), "audio/wav");
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());

        assertEquals(200, result.getResponse().getStatus());
        assertEquals("NEEDS_CLARIFICATION", response.get("status").asText());
        assertEquals(0, fakes.assistantCalls.get());
        assertEquals(0, fakes.toolCalls.get());
        assertEquals(0, repository.count());
    }

    @Test
    void catalogoSemCorrespondenciaRetornaListaVaziaPelaApi() throws Exception {
        MvcResult result = mvc.perform(get("/api/catalogo").param("titulo", "Livro Fictício Ausente"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode exemplares = objectMapper.readTree(result.getResponse().getContentAsString());
        assertTrue(exemplares.isArray());
        assertEquals(0, exemplares.size());
        assertEquals(0, repository.count());
    }

    @Test
    void dtoDeDespesaExpõeSomenteCamposDoContratoPublico() throws Exception {
        MvcResult result = postExpenseWithDescription(
                UUID.randomUUID().toString(), "papel bolha", "Embalagens", 1800);
        assertEquals(201, result.getResponse().getStatus());
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());

        Set<String> campos = new HashSet<>();
        campos.addAll(response.propertyNames());
        assertEquals(Set.of("id", "descricao", "categoria", "valorCentavos", "registradaEm", "reaproveitada"),
                campos);
        assertFalse(response.has("requestKey"));
        assertFalse(response.has("requestFingerprint"));
        assertFalse(response.has("fingerprint"));
        assertEquals(1, repository.count());
    }

    @Test
    void limitesMinimoEMaximoDeCentavosSaoInclusivos() throws Exception {
        assertEquals(201, postExpenseWithDescription(
                UUID.randomUUID().toString(), "um centavo", "Outros", 1).getResponse().getStatus());
        assertEquals(201, postExpenseWithDescription(
                UUID.randomUUID().toString(), "limite superior", "Outros", 5_000_000)
                .getResponse().getStatus());

        Set<Long> valores = new HashSet<>();
        for (JsonNode item : objectMapper.readTree(mvc.perform(get("/api/despesas"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())) {
            valores.add(item.get("valorCentavos").asLong());
        }
        assertEquals(Set.of(1L, 5_000_000L), valores);
        assertEquals(2, repository.count());
    }

    @Test
    void descricaoAceitaLimiteExatoERejeitaUmCaractereAcima() throws Exception {
        String limite = "x".repeat(180);
        String excedente = "x".repeat(181);

        assertEquals(201, postExpenseWithDescription(
                UUID.randomUUID().toString(), limite, "Outros", 500).getResponse().getStatus());
        MvcResult invalid = postExpenseWithDescription(
                UUID.randomUUID().toString(), excedente, "Outros", 500);

        assertEquals(422, invalid.getResponse().getStatus());
        assertEquals("DADOS_INVALIDOS", objectMapper.readTree(invalid.getResponse().getContentAsString())
                .get("codigo").asText());
        assertEquals(1, repository.count());
    }

    @Test
    void filtroDeCategoriaIsolaResultadosEListaOsMaisRecentesPrimeiro() throws Exception {
        postExpenseWithDescription(UUID.randomUUID().toString(), "papel bolha", "Embalagens", 1800);
        postExpenseWithDescription(UUID.randomUUID().toString(), "fitas", "Embalagens", 1900);
        postExpenseWithDescription(UUID.randomUUID().toString(), "frete", "Transporte", 2100);

        JsonNode embalagens = objectMapper.readTree(mvc.perform(get("/api/despesas")
                .param("categoria", "embalagens"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        JsonNode todas = objectMapper.readTree(mvc.perform(get("/api/despesas"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        assertEquals(2, embalagens.size());
        assertEquals(3, todas.size());
        assertEquals("EMBALAGENS", embalagens.get(0).get("categoria").asText());
        assertEquals("EMBALAGENS", embalagens.get(1).get("categoria").asText());
        Set<Long> valoresFiltrados = new HashSet<>();
        for (JsonNode item : embalagens) {
            valoresFiltrados.add(item.get("valorCentavos").asLong());
        }
        assertEquals(Set.of(1800L, 1900L), valoresFiltrados);
        Instant primeiro = Instant.parse(embalagens.get(0).get("registradaEm").asText());
        Instant segundo = Instant.parse(embalagens.get(1).get("registradaEm").asText());
        assertFalse(primeiro.isBefore(segundo));
        assertEquals(3, repository.count());
    }

    @Test
    void categoriaDesconhecidaRetornaErroDeValidacaoEstavelSemGravar() throws Exception {
        MvcResult result = mvc.perform(get("/api/despesas").param("categoria", "CategoriaInventada"))
                .andReturn();

        assertEquals(422, result.getResponse().getStatus());
        JsonNode error = objectMapper.readTree(result.getResponse().getContentAsString());
        assertEquals("DADOS_INVALIDOS", error.get("codigo").asText());
        assertEquals("Categoria não reconhecida", error.get("mensagem").asText());
        assertEquals(0, repository.count());
    }

    private MvcResult postExpense(String key, String category, long cents, int... expectedStatuses)
            throws Exception {
        MvcResult result = postExpenseWithDescription(key, "caixas de papel", category, cents);
        boolean expected = false;
        for (int status : expectedStatuses) {
            expected |= result.getResponse().getStatus() == status;
        }
        assertTrue(expected, "status inesperado: " + result.getResponse().getStatus());
        return result;
    }

    private MvcResult postExpenseWithDescription(String key, String description, String category, long cents)
            throws Exception {
        return mvc.perform(post("/api/despesas").header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expenseJson(description, category, cents)))
                .andReturn();
    }

    private MvcResult postVoice(String key, byte[] audio, String contentType) throws Exception {
        MockMultipartFile file = new MockMultipartFile("audio", "voice.wav", contentType, audio);
        return mvc.perform(multipart("/api/voz").file(file).header("Idempotency-Key", key)).andReturn();
    }

    private String expenseJson(String category, long cents) {
        return expenseJson("caixas de papel", category, cents);
    }

    private String expenseJson(String description, String category, long cents) {
        String escapedDescription = description.replace("\\", "\\\\").replace("\"", "\\\"");
        String escapedCategory = category.replace("\\", "\\\\").replace("\"", "\\\"");
        return "{\"descricao\":\"" + escapedDescription + "\",\"categoria\":\"" + escapedCategory
                + "\",\"valorCentavos\":" + cents + "}";
    }

    private void aguardarInicio(CountDownLatch prontos, CountDownLatch iniciar) {
        prontos.countDown();
        try {
            if (!iniciar.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("A barreira de início expirou");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("A chamada concorrente foi interrompida", e);
        }
    }

    private static byte[] wav() throws IOException {
        int dataLength = 32_000; // PCM mono, 8 kHz, 16-bit: 2 segundos.
        return pcmWav(8000, 16000, dataLength);
    }

    private static byte[] truncatedExtensiblePcmWav() throws IOException {
        int dataLength = 32_000;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(44 + dataLength);
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeBytes("RIFF");
        writeLittleInt(out, 36 + dataLength);
        out.writeBytes("WAVEfmt ");
        writeLittleInt(out, 16);
        writeLittleShort(out, 0xfffe);
        writeLittleShort(out, 1);
        writeLittleInt(out, 8000);
        writeLittleInt(out, 16_000);
        writeLittleShort(out, 2);
        writeLittleShort(out, 16);
        out.writeBytes("data");
        writeLittleInt(out, dataLength);
        out.write(new byte[dataLength]);
        return bytes.toByteArray();
    }

    private static byte[] extensiblePcmWav() throws IOException {
        return extensiblePcmWav(22, 16_000, 1, 32_000);
    }

    private static byte[] extensiblePcmWav(int extensionSize, int declaredBytesPerSecond,
            int subFormatData1, int dataLength) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(68 + dataLength);
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeBytes("RIFF");
        writeLittleInt(out, 60 + dataLength);
        out.writeBytes("WAVEfmt ");
        writeLittleInt(out, 40);
        writeLittleShort(out, 0xfffe);
        writeLittleShort(out, 1);
        writeLittleInt(out, 8000);
        writeLittleInt(out, declaredBytesPerSecond);
        writeLittleShort(out, 2);
        writeLittleShort(out, 16);
        writeLittleShort(out, extensionSize);
        writeLittleShort(out, 16);
        writeLittleInt(out, 4);
        writeLittleInt(out, subFormatData1);
        writeLittleShort(out, 0);
        writeLittleShort(out, 0x0010);
        out.write(new byte[] {(byte) 0x80, 0, 0, (byte) 0xaa, 0, 0x38, (byte) 0x9b, 0x71});
        out.writeBytes("data");
        writeLittleInt(out, dataLength);
        out.write(new byte[dataLength]);
        return bytes.toByteArray();
    }

    private static byte[] pcmWav(int sampleRate, int declaredBytesPerSecond, int dataLength) throws IOException {
        return wavWithHeader(1, sampleRate, 1, declaredBytesPerSecond, 2, 16, dataLength);
    }

    private static byte[] wavWithHeader(int audioFormat, int sampleRate, int channels,
            int declaredBytesPerSecond, int blockAlign, int bitsPerSample, int dataLength) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(44 + dataLength);
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeBytes("RIFF");
        writeLittleInt(out, 36 + dataLength);
        out.writeBytes("WAVEfmt ");
        writeLittleInt(out, 16);
        writeLittleShort(out, audioFormat);
        writeLittleShort(out, channels);
        writeLittleInt(out, sampleRate);
        writeLittleInt(out, declaredBytesPerSecond);
        writeLittleShort(out, blockAlign);
        writeLittleShort(out, bitsPerSample);
        out.writeBytes("data");
        writeLittleInt(out, dataLength);
        out.write(new byte[dataLength]);
        return bytes.toByteArray();
    }
    private static void writeLittleInt(DataOutputStream out, int value) throws IOException {
        out.writeByte(value & 0xff);
        out.writeByte((value >>> 8) & 0xff);
        out.writeByte((value >>> 16) & 0xff);
        out.writeByte((value >>> 24) & 0xff);
    }

    private static void writeLittleShort(DataOutputStream out, int value) throws IOException {
        out.writeByte(value & 0xff);
        out.writeByte((value >>> 8) & 0xff);
    }

    @TestConfiguration
    static class FakeAdaptersConfiguration {
        @Bean
        FakeAdapters fakeAdapters() {
            return new FakeAdapters();
        }
    }

    static class FakeAdapters implements AudioTranscriber, VoiceAssistant, AudioSynthesizer {
        volatile String transcription = VALID_EXPENSE;
        final AtomicBoolean transcriptionFailure = new AtomicBoolean();
        final AtomicBoolean synthesisFailure = new AtomicBoolean();
        final AtomicBoolean ignoreAssistantInterruption = new AtomicBoolean();
        final AtomicBoolean repeatToolProposal = new AtomicBoolean();
        final AtomicBoolean skipExpenseToolProposal = new AtomicBoolean();
        final AtomicInteger transcriptionCalls = new AtomicInteger();
        final AtomicInteger toolCalls = new AtomicInteger();
        final AtomicInteger assistantCalls = new AtomicInteger();
        final AtomicInteger catalogToolCalls = new AtomicInteger();
        volatile CountDownLatch lateToolCallbackFinished = new CountDownLatch(1);
        volatile CountDownLatch releaseLateToolCallback = new CountDownLatch(1);
        volatile String lateToolResponse;

        @Override
        public String transcrever(byte[] audioWav) {
            transcriptionCalls.incrementAndGet();
            if (transcriptionFailure.get()) {
                throw new IllegalStateException("falha simulada de transcrição");
            }
            return transcription;
        }

        @Override
        public String responder(String transcricao, List<Object> ferramentasPermitidas) {
            assistantCalls.incrementAndGet();
            if (ferramentasPermitidas.size() != 1) {
                throw new IllegalStateException("Somente a ferramenta de despesa validada é permitida");
            }
            Object tool = ferramentasPermitidas.get(0);
            if (tool instanceof RegisterExpenseTool expenseTool) {
                if (skipExpenseToolProposal.get()) {
                    return "Resposta sem proposta de registro.";
                }
                toolCalls.incrementAndGet();
                if (ignoreAssistantInterruption.get()) {
                    try {
                        new CountDownLatch(1).await();
                    } catch (InterruptedException ignored) {
                        try {
                            releaseLateToolCallback.await();
                        } catch (InterruptedException interruptedAgain) {
                            Thread.currentThread().interrupt();
                            lateToolResponse = "callback interrompido antes de tentar o registro";
                            lateToolCallbackFinished.countDown();
                            return lateToolResponse;
                        }
                        lateToolResponse = expenseTool.solicitarRegistroDespesa();
                        lateToolCallbackFinished.countDown();
                        return lateToolResponse;
                    }
                }
                String response = expenseTool.solicitarRegistroDespesa();
                if (repeatToolProposal.get()) {
                    response = expenseTool.solicitarRegistroDespesa();
                    toolCalls.incrementAndGet();
                }
                return response;
            }
            if (tool instanceof CatalogoConsultaTool catalogTool) {
                catalogToolCalls.incrementAndGet();
                return Integer.toString(catalogTool.consultarExemplares().size());
            }
            throw new IllegalStateException("Ferramenta não permitida");
        }

        @Override
        public byte[] sintetizarMp3(String texto) {
            if (synthesisFailure.get()) {
                throw new IllegalStateException("falha simulada de síntese");
            }
            return "ID3fake".getBytes(StandardCharsets.US_ASCII);
        }

        void reset() {
            transcription = VALID_EXPENSE;
            transcriptionFailure.set(false);
            synthesisFailure.set(false);
            ignoreAssistantInterruption.set(false);
            repeatToolProposal.set(false);
            skipExpenseToolProposal.set(false);
            transcriptionCalls.set(0);
            toolCalls.set(0);
            assistantCalls.set(0);
            catalogToolCalls.set(0);
            lateToolCallbackFinished = new CountDownLatch(1);
            releaseLateToolCallback = new CountDownLatch(1);
            lateToolResponse = null;
        }
    }
}

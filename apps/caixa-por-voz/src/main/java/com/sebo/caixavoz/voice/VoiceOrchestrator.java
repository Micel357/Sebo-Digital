package com.sebo.caixavoz.voice;

import com.sebo.caixavoz.despesa.DespesaRecibo;
import com.sebo.caixavoz.despesa.DespesaUseCases;
import com.sebo.caixavoz.despesa.IdempotencyKeys;
import com.sebo.caixavoz.catalogo.CatalogoConsultaTool;
import com.sebo.caixavoz.catalogo.CatalogoLivros;
import com.sebo.caixavoz.catalogo.CatalogoVoiceParser;
import com.sebo.caixavoz.catalogo.LivroResumo;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class VoiceOrchestrator {
    private final AudioTranscriber transcriber;
    private final VoiceAssistant assistant;
    private final AudioSynthesizer synthesizer;
    private final AudioUploadPolicy audioPolicy;
    private final TimedVoiceCalls timedCalls;
    private final ExpenseVoiceParser expenseParser;
    private final DespesaUseCases expenseUseCases;
    private final CatalogoLivros catalogo;
    private final CatalogoVoiceParser catalogoParser;
    private final int maxResponseAudioBytes;

    public VoiceOrchestrator(AudioTranscriber transcriber, VoiceAssistant assistant,
            AudioSynthesizer synthesizer, AudioUploadPolicy audioPolicy, TimedVoiceCalls timedCalls,
            ExpenseVoiceParser expenseParser, DespesaUseCases expenseUseCases,
            CatalogoLivros catalogo, CatalogoVoiceParser catalogoParser,
            @Value("${caixa.voice.max-response-audio-bytes:5242880}") int maxResponseAudioBytes) {
        this.transcriber = transcriber;
        this.assistant = assistant;
        this.synthesizer = synthesizer;
        this.audioPolicy = audioPolicy;
        this.timedCalls = timedCalls;
        this.expenseParser = expenseParser;
        this.expenseUseCases = expenseUseCases;
        this.catalogo = catalogo;
        this.catalogoParser = catalogoParser;
        this.maxResponseAudioBytes = maxResponseAudioBytes;
    }

    public VoiceResponse process(String idempotencyKey, byte[] audio, String contentType) {
        String trustedKey = IdempotencyKeys.parse(idempotencyKey).toString();
        audioPolicy.validar(audio, contentType);

        String transcription = timedCalls.executar(VoiceStageException.Stage.TRANSCRIPTION,
                () -> transcriber.transcrever(audio));
        if (transcription == null || transcription.isBlank() || transcription.length() > 2000) {
            return withSpeech("NEEDS_CLARIFICATION",
                    "Não consegui identificar uma solicitação. Nenhuma despesa foi registrada.", null);
        }

        Optional<String> requestedTitle = catalogoParser.titulo(transcription);
        if (requestedTitle.isPresent()) {
            return consultCatalog(requestedTitle.get(), transcription);
        }

        AnaliseDespesaVoz analysis = expenseParser.analisar(transcription);
        if (analysis.tipo() == AnaliseDespesaVoz.Tipo.AMBIGUA_OU_INVALIDA) {
            return withSpeech("NEEDS_CLARIFICATION", analysis.mensagem(), null);
        }
        if (analysis.tipo() == AnaliseDespesaVoz.Tipo.NAO_E_DESPESA) {
            return withSpeech("NEEDS_CLARIFICATION",
                    "Não reconheci uma despesa com valor e categoria claros. Nenhuma despesa foi registrada.", null);
        }

        Optional<DespesaRecibo> existingReceipt = expenseUseCases.buscarRepeticao(trustedKey, analysis.comando());
        if (existingReceipt.isPresent()) {
            return registered(existingReceipt.get());
        }

        RegisterExpenseTool tool = new RegisterExpenseTool(trustedKey, analysis.comando());
        try {
            timedCalls.executar(VoiceStageException.Stage.ASSISTANT,
                    () -> assistant.responder(transcription, List.of(tool)));
        } catch (RuntimeException failure) {
            tool.descartar();
            throw failure;
        }

        Optional<RegisterExpenseTool.Proposta> proposal = tool.confirmarAposRetornoNormal();
        if (proposal.isEmpty()) {
            return withSpeech("NOT_REGISTERED",
                    "Não confirmei o registro e não vou afirmar que foi salvo. Nenhuma nova despesa foi registrada.", null);
        }
        RegisterExpenseTool.Proposta confirmed = proposal.get();
        DespesaRecibo receipt = expenseUseCases.registrar(confirmed.idempotencyKey(), confirmed.command()).recibo();
        return registered(receipt);
    }

    private VoiceResponse registered(DespesaRecibo receipt) {
        String text = "Despesa registrada: " + receipt.categoria().name() + ", "
                + receipt.valorCentavos() + " centavos. Identificador: " + receipt.id() + ".";
        return withSpeech("REGISTERED", text, receipt);
    }

    private VoiceResponse consultCatalog(String title, String transcription) {
        CatalogoConsultaTool tool = new CatalogoConsultaTool(catalogo, title);
        try {
            timedCalls.executar(VoiceStageException.Stage.ASSISTANT,
                    () -> assistant.responder(transcription, List.of(tool)));
        } catch (VoiceStageException e) {
            if (tool.resultado() == null) {
                throw e;
            }
        }
        List<LivroResumo> books = tool.resultado();
        if (books == null) {
            return withSpeech("NOT_QUERIED",
                    "Não confirmei a consulta ao catálogo e não vou inventar uma resposta.", null);
        }
        String text = books.isEmpty()
                ? "Não encontrei exemplares para o título " + title + "."
                : "Encontrei " + books.size() + " exemplar(es): " + books.stream()
                        .map(book -> "ID " + book.id() + ", " + book.titulo() + ", " + book.autor()
                                + ", estado " + book.estado())
                        .collect(java.util.stream.Collectors.joining("; ")) + ".";
        return withSpeech("CATALOG_RESULT", text, null);
    }

    private VoiceResponse withSpeech(String status, String text, DespesaRecibo receipt) {
        try {
            byte[] audio = timedCalls.executar(VoiceStageException.Stage.SYNTHESIS,
                    () -> synthesizer.sintetizarMp3(text));
            if (audio == null || audio.length == 0 || audio.length > maxResponseAudioBytes) {
                throw new IllegalStateException("Resposta de áudio vazia ou acima do limite");
            }
            return new VoiceResponse(status, text, receipt == null ? null : receipt.id(),
                    receipt == null ? null : receipt.valorCentavos(), "AVAILABLE", "audio/mpeg", audio);
        } catch (RuntimeException failure) {
            String fallback = receipt == null
                    ? text + " A resposta em áudio ficou indisponível."
                    : text + " A despesa já foi salva, mas o áudio falhou. Não repita o lançamento; use o identificador acima para conferência.";
            return new VoiceResponse(status, fallback, receipt == null ? null : receipt.id(),
                    receipt == null ? null : receipt.valorCentavos(), "UNAVAILABLE", null, null);
        }
    }
}

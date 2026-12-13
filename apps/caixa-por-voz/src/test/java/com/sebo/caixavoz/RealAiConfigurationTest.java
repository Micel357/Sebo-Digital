package com.sebo.caixavoz;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sebo.caixavoz.voice.AudioSynthesizer;
import com.sebo.caixavoz.voice.AudioTranscriber;
import com.sebo.caixavoz.voice.DemoAiUnavailableConfiguration;
import com.sebo.caixavoz.voice.RealAiConfiguration;
import com.sebo.caixavoz.voice.VoiceAssistant;
import com.sebo.caixavoz.voice.VoiceStageException;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.audio.tts.TextToSpeechModel;
import org.springframework.ai.audio.transcription.TranscriptionModel;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClient.CallResponseSpec;
import org.springframework.ai.chat.client.ChatClient.ChatClientRequestSpec;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.io.Resource;

class RealAiConfigurationTest {
    @Test
    void perfilRealRegistraAdaptersEEncaminhaChamadasSemProvedorExterno() throws IOException {
        byte[] wav = new byte[] { 1, 2, 3, 4 };
        byte[] mp3 = new byte[] { 9, 8, 7 };

        ChatClient client = mock(ChatClient.class);
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        ChatClientRequestSpec request = mock(ChatClientRequestSpec.class);
        CallResponseSpec response = mock(CallResponseSpec.class);
        when(builder.build()).thenReturn(client);
        when(client.prompt()).thenReturn(request);
        when(request.system(anyString())).thenReturn(request);
        when(request.user(anyString())).thenReturn(request);
        when(request.tools(any(Object[].class))).thenReturn(request);
        when(request.call()).thenReturn(response);
        when(response.content()).thenReturn("Proposta recebida.");

        TranscriptionModel transcriptionModel = mock(TranscriptionModel.class);
        when(transcriptionModel.transcribe(any(Resource.class))).thenReturn("Gastei R$ 18 com embalagens");
        TextToSpeechModel speechModel = mock(TextToSpeechModel.class);
        when(speechModel.call("Despesa fictícia registrada.")).thenReturn(mp3);

        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().setActiveProfiles("real");
            context.registerBean(ChatClient.Builder.class, () -> builder);
            context.registerBean(TranscriptionModel.class, () -> transcriptionModel);
            context.registerBean(TextToSpeechModel.class, () -> speechModel);
            context.register(RealAiConfiguration.class, DemoAiUnavailableConfiguration.class);
            context.refresh();

            AudioTranscriber transcriber = context.getBean(AudioTranscriber.class);
            VoiceAssistant assistant = context.getBean(VoiceAssistant.class);
            AudioSynthesizer synthesizer = context.getBean(AudioSynthesizer.class);
            assertNotNull(transcriber);
            assertNotNull(assistant);
            assertNotNull(synthesizer);

            assertEquals("Gastei R$ 18 com embalagens", transcriber.transcrever(wav));
            ArgumentCaptor<Resource> resource = ArgumentCaptor.forClass(Resource.class);
            verify(transcriptionModel).transcribe(resource.capture());
            assertEquals("voice-command.wav", resource.getValue().getFilename());
            assertArrayEquals(wav, resource.getValue().getContentAsByteArray());

            Object tool = new Object();
            assertEquals("Proposta recebida.", assistant.responder("transcrição", List.of(tool)));
            ArgumentCaptor<Object[]> suppliedTools = ArgumentCaptor.forClass(Object[].class);
            verify(request).tools(suppliedTools.capture());
            assertArrayEquals(new Object[] { tool }, suppliedTools.getValue());

            assertArrayEquals(mp3, synthesizer.sintetizarMp3("Despesa fictícia registrada."));
            verify(speechModel).call("Despesa fictícia registrada.");
        }
    }

    @Test
    void perfilDemoNaoRegistraAdaptersDaConfiguracaoReal() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().setActiveProfiles("demo");
            context.register(RealAiConfiguration.class, DemoAiUnavailableConfiguration.class);
            context.refresh();

            assertNotNull(context.getBean(AudioTranscriber.class));
            assertNotNull(context.getBean(VoiceAssistant.class));
            assertNotNull(context.getBean(AudioSynthesizer.class));
            assertThrows(VoiceStageException.class,
                    () -> context.getBean(AudioTranscriber.class).transcrever(new byte[0]));
        }
    }
}

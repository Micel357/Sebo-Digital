package com.sebo.caixavoz.voice;

import java.util.List;
import org.springframework.ai.audio.tts.TextToSpeechModel;
import org.springframework.ai.audio.transcription.TranscriptionModel;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ByteArrayResource;

@Configuration
@Profile("real")
public class RealAiConfiguration {
    @Bean
    ChatClient caixaChatClient(ChatClient.Builder builder) {
        return builder.build();
    }

    @Bean
    AudioTranscriber openAiAudioTranscriber(TranscriptionModel transcriptionModel) {
        return wav -> transcriptionModel.transcribe(new ByteArrayResource(wav) {
            @Override
            public String getFilename() {
                return "voice-command.wav";
            }
        });
    }

    @Bean
    VoiceAssistant springAiVoiceAssistant(ChatClient caixaChatClient) {
        return (transcription, tools) -> caixaChatClient.prompt()
                .system("Você auxilia um caixa de sebo. Use somente as ferramentas fornecidas. Nunca diga que uma despesa foi registrada sem executar a ferramenta de registro.")
                .user(transcription)
                .tools(tools.toArray())
                .call()
                .content();
    }

    @Bean
    AudioSynthesizer openAiAudioSynthesizer(TextToSpeechModel speechModel) {
        return speechModel::call;
    }
}

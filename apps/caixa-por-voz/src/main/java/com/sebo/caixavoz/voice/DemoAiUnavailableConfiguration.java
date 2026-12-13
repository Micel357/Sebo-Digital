package com.sebo.caixavoz.voice;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("demo & !real")
public class DemoAiUnavailableConfiguration {
    @Bean
    AudioTranscriber demoTranscriberUnavailable() {
        return ignored -> { throw new VoiceStageException(VoiceStageException.Stage.TRANSCRIPTION); };
    }

    @Bean
    VoiceAssistant demoAssistantUnavailable() {
        return (ignoredTranscription, ignoredTools) -> {
            throw new VoiceStageException(VoiceStageException.Stage.ASSISTANT);
        };
    }

    @Bean
    AudioSynthesizer demoSynthesizerUnavailable() {
        return ignored -> { throw new VoiceStageException(VoiceStageException.Stage.SYNTHESIS); };
    }
}

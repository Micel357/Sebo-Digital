package com.sebo.caixavoz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sebo.caixavoz.voice.AudioSynthesizer;
import com.sebo.caixavoz.voice.AudioTranscriber;
import com.sebo.caixavoz.voice.VoiceAssistant;
import com.sebo.caixavoz.voice.VoiceStageException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.datasource.url=jdbc:h2:mem:caixavoz-demo-profile;MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
@ActiveProfiles("demo")
class DemoProfileStartupTest {
    @Autowired private Environment environment;
    @Autowired private AudioTranscriber transcriber;
    @Autowired private VoiceAssistant assistant;
    @Autowired private AudioSynthesizer synthesizer;

    @Test
    void iniciaSemChaveEUsaAdaptersLocaisQueFalhamExplicitamente() {
        assertNull(environment.getProperty("spring.ai.openai.api-key"));
        assertEquals("none", environment.getProperty("spring.ai.model.chat"));
        assertEquals("none", environment.getProperty("spring.ai.model.audio.transcription"));
        assertEquals("none", environment.getProperty("spring.ai.model.audio.speech"));
        assertEquals("none", environment.getProperty("spring.ai.model.embedding"));
        assertEquals("none", environment.getProperty("spring.ai.model.image"));
        assertEquals("none", environment.getProperty("spring.ai.model.moderation"));
        assertNotNull(transcriber);
        assertNotNull(assistant);
        assertNotNull(synthesizer);

        VoiceStageException transcriptionFailure = assertThrows(VoiceStageException.class,
                () -> transcriber.transcrever(new byte[0]));
        assertEquals(VoiceStageException.Stage.TRANSCRIPTION, transcriptionFailure.stage());
        VoiceStageException assistantFailure = assertThrows(VoiceStageException.class,
                () -> assistant.responder("", java.util.List.of()));
        assertEquals(VoiceStageException.Stage.ASSISTANT, assistantFailure.stage());
        VoiceStageException synthesisFailure = assertThrows(VoiceStageException.class,
                () -> synthesizer.sintetizarMp3(""));
        assertEquals(VoiceStageException.Stage.SYNTHESIS, synthesisFailure.stage());
    }
}

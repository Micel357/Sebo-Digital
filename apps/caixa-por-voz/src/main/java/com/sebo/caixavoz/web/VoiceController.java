package com.sebo.caixavoz.web;

import com.sebo.caixavoz.voice.AudioPayloadInvalidoException;
import com.sebo.caixavoz.voice.VoiceOrchestrator;
import java.io.IOException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import com.sebo.caixavoz.voice.VoiceResponse;

@RestController
@RequestMapping("/api/voz")
public class VoiceController {
    private final VoiceOrchestrator orchestrator;

    public VoiceController(VoiceOrchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    @PostMapping(consumes = "multipart/form-data")
    public VoiceResponse process(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestPart("audio") MultipartFile audio) {
        try {
            return orchestrator.process(idempotencyKey, audio.getBytes(), audio.getContentType());
        } catch (IOException e) {
            throw new AudioPayloadInvalidoException("Não foi possível ler o áudio enviado");
        }
    }
}

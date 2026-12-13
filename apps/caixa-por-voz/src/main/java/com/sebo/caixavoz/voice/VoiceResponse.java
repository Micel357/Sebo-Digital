package com.sebo.caixavoz.voice;

import java.util.UUID;

public record VoiceResponse(
        String status,
        String texto,
        UUID despesaId,
        Long valorCentavos,
        String audioStatus,
        String audioContentType,
        byte[] audioBase64) {
}

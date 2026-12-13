package com.sebo.caixavoz.voice;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AudioUploadPolicy {
    private final int maxBytes;
    private final int maxDurationSeconds;

    public AudioUploadPolicy(
            @Value("${caixa.voice.max-file-bytes:10485760}") int maxBytes,
            @Value("${caixa.voice.max-duration-seconds:60}") int maxDurationSeconds) {
        this.maxBytes = maxBytes;
        this.maxDurationSeconds = maxDurationSeconds;
    }

    public void validar(byte[] wav, String contentType) {
        if (wav == null || wav.length == 0) {
            throw new AudioPayloadInvalidoException("Envie um áudio WAV não vazio");
        }
        if (wav.length > maxBytes) {
            throw new AudioMuitoGrandeException();
        }
        String mediaType = contentType == null ? "" : contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        if (!mediaType.equals("audio/wav") && !mediaType.equals("audio/x-wav")) {
            throw new AudioFormatInvalidoException("Formato aceito: WAV (audio/wav)");
        }
        validarDuracaoWav(wav);
    }

    private void validarDuracaoWav(byte[] wav) {
        if (wav.length < 44 || !ascii(wav, 0, 4).equals("RIFF") || !ascii(wav, 8, 4).equals("WAVE")) {
            throw new AudioPayloadInvalidoException("O arquivo não contém um cabeçalho WAV válido");
        }

        long declaredRiffSize = unsignedInt(wav, 4);
        if (declaredRiffSize + 8L > wav.length || declaredRiffSize < 36) {
            throw new AudioPayloadInvalidoException("Tamanho WAV inconsistente");
        }

        long bytesPerSecond = -1;
        long dataLength = -1;
        int offset = 12;
        while (offset + 8 <= wav.length) {
            String chunk = ascii(wav, offset, 4);
            long chunkLength = unsignedInt(wav, offset + 4);
            long chunkData = offset + 8L;
            if (chunkData + chunkLength > wav.length) {
                throw new AudioPayloadInvalidoException("Bloco WAV truncado");
            }
            if (chunk.equals("fmt ") && chunkLength >= 16) {
                bytesPerSecond = unsignedInt(wav, offset + 16);
            } else if (chunk.equals("data")) {
                dataLength = chunkLength;
            }
            long next = chunkData + chunkLength + (chunkLength & 1L);
            if (next > Integer.MAX_VALUE) {
                break;
            }
            offset = (int) next;
        }

        if (bytesPerSecond <= 0 || dataLength <= 0) {
            throw new AudioPayloadInvalidoException("WAV deve conter formato e áudio");
        }
        if (dataLength > bytesPerSecond * maxDurationSeconds) {
            throw new AudioPayloadInvalidoException("Áudio deve ter no máximo 60 segundos");
        }
    }

    private String ascii(byte[] bytes, int offset, int length) {
        return new String(bytes, offset, length, StandardCharsets.US_ASCII);
    }

    private long unsignedInt(byte[] bytes, int offset) {
        return (bytes[offset] & 0xffL)
                | ((bytes[offset + 1] & 0xffL) << 8)
                | ((bytes[offset + 2] & 0xffL) << 16)
                | ((bytes[offset + 3] & 0xffL) << 24);
    }
}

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
        if (declaredRiffSize + 8L != wav.length || declaredRiffSize < 36) {
            throw new AudioPayloadInvalidoException("Tamanho WAV inconsistente");
        }

        long bytesPerSecond = -1;
        long blockAlign = -1;
        long dataLength = -1;
        boolean formatSeen = false;
        boolean dataSeen = false;
        int offset = 12;
        while (offset + 8 <= wav.length) {
            String chunk = ascii(wav, offset, 4);
            long chunkLength = unsignedInt(wav, offset + 4);
            long chunkData = offset + 8L;
            if (chunkData + chunkLength > wav.length) {
                throw new AudioPayloadInvalidoException("Bloco WAV truncado");
            }
            if (chunk.equals("fmt ")) {
                if (formatSeen || chunkLength < 16) {
                    throw new AudioPayloadInvalidoException("Bloco de formato WAV ausente ou duplicado");
                }
                formatSeen = true;

                int audioFormat = unsignedShort(wav, (int) chunkData);
                long channels = unsignedShort(wav, (int) chunkData + 2);
                long sampleRate = unsignedInt(wav, (int) chunkData + 4);
                long declaredBytesPerSecond = unsignedInt(wav, (int) chunkData + 8);
                long declaredBlockAlign = unsignedShort(wav, (int) chunkData + 12);
                long bitsPerSample = unsignedShort(wav, (int) chunkData + 14);

                if (audioFormat != 1 && audioFormat != 0xFFFE) {
                    throw new AudioPayloadInvalidoException("Formato aceito: WAV PCM sem compressão");
                }
                if (audioFormat == 0xFFFE) {
                    if (chunkLength < 40) {
                        throw new AudioPayloadInvalidoException("Bloco PCM extensível WAV truncado");
                    }
                    long extensionSize = unsignedShort(wav, (int) chunkData + 16);
                    if (extensionSize < 22 || 18L + extensionSize > chunkLength
                            || !isPcmSubFormat(wav, (int) chunkData + 24)) {
                        throw new AudioPayloadInvalidoException("WAV extensível deve declarar subtipo PCM");
                    }
                    long validBitsPerSample = unsignedShort(wav, (int) chunkData + 18);
                    long channelMask = unsignedInt(wav, (int) chunkData + 20);
                    if (validBitsPerSample < 1 || validBitsPerSample > bitsPerSample
                            || (channelMask != 0 && Long.bitCount(channelMask) != channels)) {
                        throw new AudioPayloadInvalidoException("Metadados PCM extensível inconsistentes");
                    }
                }

                if (channels < 1 || channels > 2 || sampleRate < 8000 || sampleRate > 96000
                        || (bitsPerSample != 8 && bitsPerSample != 16
                                && bitsPerSample != 24 && bitsPerSample != 32)) {
                    throw new AudioPayloadInvalidoException("Parâmetros PCM WAV não suportados");
                }

                blockAlign = channels * (bitsPerSample / 8);
                bytesPerSecond = sampleRate * blockAlign;
                if (declaredBlockAlign != blockAlign || declaredBytesPerSecond != bytesPerSecond) {
                    throw new AudioPayloadInvalidoException("Metadados PCM WAV inconsistentes");
                }
            } else if (chunk.equals("data")) {
                if (!formatSeen || dataSeen) {
                    throw new AudioPayloadInvalidoException("Bloco de áudio WAV ausente de formato ou duplicado");
                }
                dataSeen = true;
                dataLength = chunkLength;
            }
            long next = chunkData + chunkLength + (chunkLength & 1L);
            if (next > wav.length) {
                throw new AudioPayloadInvalidoException("Bloco WAV truncado");
            }
            offset = (int) next;
        }

        if (!formatSeen || !dataSeen || bytesPerSecond <= 0 || blockAlign <= 0
                || dataLength <= 0 || dataLength % blockAlign != 0) {
            throw new AudioPayloadInvalidoException("WAV deve conter formato PCM e áudio alinhado");
        }
        if (dataLength > bytesPerSecond * maxDurationSeconds) {
            throw new AudioPayloadInvalidoException(
                    "Áudio deve ter no máximo " + maxDurationSeconds + " segundos");
        }
    }

    private String ascii(byte[] bytes, int offset, int length) {
        return new String(bytes, offset, length, StandardCharsets.US_ASCII);
    }

    private boolean isPcmSubFormat(byte[] bytes, int offset) {
        return unsignedInt(bytes, offset) == 1
                && unsignedShort(bytes, offset + 4) == 0
                && unsignedShort(bytes, offset + 6) == 0x0010
                && bytes[offset + 8] == (byte) 0x80
                && bytes[offset + 9] == 0
                && bytes[offset + 10] == 0
                && bytes[offset + 11] == (byte) 0xaa
                && bytes[offset + 12] == 0
                && bytes[offset + 13] == 0x38
                && bytes[offset + 14] == (byte) 0x9b
                && bytes[offset + 15] == 0x71;
    }

    private int unsignedShort(byte[] bytes, int offset) {
        return (bytes[offset] & 0xff) | ((bytes[offset + 1] & 0xff) << 8);
    }

    private long unsignedInt(byte[] bytes, int offset) {
        return (bytes[offset] & 0xffL)
                | ((bytes[offset + 1] & 0xffL) << 8)
                | ((bytes[offset + 2] & 0xffL) << 16)
                | ((bytes[offset + 3] & 0xffL) << 24);
    }
}

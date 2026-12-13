package com.sebo.caixavoz.voice;

public interface AudioTranscriber {
    String transcrever(byte[] audioWav);
}

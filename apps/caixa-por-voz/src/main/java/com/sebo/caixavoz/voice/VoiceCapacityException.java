package com.sebo.caixavoz.voice;

public class VoiceCapacityException extends RuntimeException {
    public VoiceCapacityException() {
        super("Muitas operações de voz em andamento; tente novamente mais tarde");
    }
}

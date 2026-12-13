package com.sebo.caixavoz.voice;

public class AudioMuitoGrandeException extends RuntimeException {
    public AudioMuitoGrandeException() {
        super("Áudio excede o limite de 10 MiB");
    }
}

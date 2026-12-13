package com.sebo.caixavoz.voice;

public class VoiceStageException extends RuntimeException {
    public enum Stage {
        TRANSCRIPTION("TRANSCRIPTION_FAILED", "Não foi possível transcrever o áudio"),
        ASSISTANT("ASSISTANT_FAILED", "Não foi possível concluir a interpretação"),
        SYNTHESIS("SYNTHESIS_FAILED", "Não foi possível sintetizar a resposta em áudio");

        private final String code;
        private final String publicMessage;

        Stage(String code, String publicMessage) {
            this.code = code;
            this.publicMessage = publicMessage;
        }
    }

    private final Stage stage;

    public VoiceStageException(Stage stage, Throwable cause) {
        super(stage.publicMessage, cause);
        this.stage = stage;
    }

    public VoiceStageException(Stage stage) {
        super(stage.publicMessage);
        this.stage = stage;
    }

    public Stage stage() { return stage; }
    public String code() { return stage.code; }
}

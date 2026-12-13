package com.sebo.caixavoz.voice;

import java.util.List;

public interface VoiceAssistant {
    String responder(String transcricao, List<Object> ferramentasPermitidas);
}

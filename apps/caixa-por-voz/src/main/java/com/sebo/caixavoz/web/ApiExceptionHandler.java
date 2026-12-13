package com.sebo.caixavoz.web;

import com.sebo.caixavoz.despesa.DespesaInvalidaException;
import com.sebo.caixavoz.despesa.IdempotencyConflictException;
import com.sebo.caixavoz.despesa.IdempotencyKeyInvalidaException;
import com.sebo.caixavoz.catalogo.TituloCatalogoInvalidoException;
import com.sebo.caixavoz.voice.AudioFormatInvalidoException;
import com.sebo.caixavoz.voice.AudioMuitoGrandeException;
import com.sebo.caixavoz.voice.AudioPayloadInvalidoException;
import com.sebo.caixavoz.voice.VoiceCapacityException;
import com.sebo.caixavoz.voice.VoiceStageException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(DespesaInvalidaException.class)
    public ResponseEntity<RespostaErro> despesaInvalida(DespesaInvalidaException exception) {
        return ResponseEntity.status(422).body(new RespostaErro("DADOS_INVALIDOS", exception.getMessage()));
    }

    @ExceptionHandler(IdempotencyKeyInvalidaException.class)
    public ResponseEntity<RespostaErro> chaveInvalida(IdempotencyKeyInvalidaException exception) {
        return error(HttpStatus.BAD_REQUEST, "CHAVE_IDEMPOTENCIA_INVALIDA", exception.getMessage());
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    public ResponseEntity<RespostaErro> chaveReutilizada(IdempotencyConflictException exception) {
        return error(HttpStatus.CONFLICT, "CHAVE_IDEMPOTENCIA_REUTILIZADA", exception.getMessage());
    }

    @ExceptionHandler(TituloCatalogoInvalidoException.class)
    public ResponseEntity<RespostaErro> tituloCatalogoInvalido(TituloCatalogoInvalidoException exception) {
        return error(HttpStatus.BAD_REQUEST, "TITULO_INVALIDO", exception.getMessage());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<RespostaErro> requisicaoInvalida(Exception exception) {
        return error(HttpStatus.BAD_REQUEST, "REQUISICAO_INVALIDA", "Confira os campos enviados");
    }

    @ExceptionHandler(AudioFormatInvalidoException.class)
    public ResponseEntity<RespostaErro> formatoAudio(AudioFormatInvalidoException exception) {
        return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "FORMATO_AUDIO_INVALIDO", exception.getMessage());
    }

    @ExceptionHandler({AudioMuitoGrandeException.class, MaxUploadSizeExceededException.class})
    public ResponseEntity<RespostaErro> audioGrande(Exception exception) {
        return error(HttpStatus.PAYLOAD_TOO_LARGE, "AUDIO_MUITO_GRANDE", "O áudio excede o limite permitido");
    }

    @ExceptionHandler(AudioPayloadInvalidoException.class)
    public ResponseEntity<RespostaErro> audioInvalido(AudioPayloadInvalidoException exception) {
        return ResponseEntity.status(422).body(new RespostaErro("AUDIO_INVALIDO", exception.getMessage()));
    }

    @ExceptionHandler(VoiceStageException.class)
    public ResponseEntity<RespostaErro> etapaDeVoz(VoiceStageException exception) {
        return ResponseEntity.status(502).body(new RespostaErro(exception.code(), exception.getMessage()));
    }

    @ExceptionHandler(VoiceCapacityException.class)
    public ResponseEntity<RespostaErro> capacidadeDeVoz(VoiceCapacityException exception) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "SERVICO_DE_VOZ_OCUPADO", exception.getMessage());
    }

    private ResponseEntity<RespostaErro> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new RespostaErro(code, message));
    }
}

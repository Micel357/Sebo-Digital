package com.sebo.caixavoz.despesa;

public class IdempotencyKeyInvalidaException extends RuntimeException {
    public IdempotencyKeyInvalidaException() {
        super("Envie um Idempotency-Key no formato UUID canônico");
    }
}

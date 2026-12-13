package com.sebo.caixavoz.despesa;

public class IdempotencyConflictException extends RuntimeException {
    public IdempotencyConflictException() {
        super("Idempotency-Key já foi usada com dados diferentes");
    }
}

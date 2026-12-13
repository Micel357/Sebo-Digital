package com.sebo.caixavoz.despesa;

import java.util.UUID;

public final class IdempotencyKeys {
    private IdempotencyKeys() {
    }

    public static UUID parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IdempotencyKeyInvalidaException();
        }
        String trimmed = raw.trim();
        final UUID parsed;
        try {
            parsed = UUID.fromString(trimmed);
        } catch (IllegalArgumentException e) {
            throw new IdempotencyKeyInvalidaException();
        }
        if (!parsed.toString().equalsIgnoreCase(trimmed)) {
            throw new IdempotencyKeyInvalidaException();
        }
        return parsed;
    }
}

package com.nosql.chat.model;

import java.time.Instant;
import java.util.UUID;

public record Usuario(
        UUID userId,
        String username,
        String nomeCompleto,
        String email,
        String status,
        Instant dataCriacao
) {
}

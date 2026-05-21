package com.nosql.chat.model;

import java.time.Instant;
import java.util.UUID;

public record Conversa(
        UUID conversaId,
        String titulo,
        String tipo,
        Instant dataCriacao
) {
}

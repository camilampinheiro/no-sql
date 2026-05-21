package com.nosql.chat.model;

import java.time.Instant;
import java.util.UUID;

public record Participante(
        UUID conversaId,
        UUID userId,
        String username,
        Instant dataEntrada,
        Instant ultimaLeitura
) {
}

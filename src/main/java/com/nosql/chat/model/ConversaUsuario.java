package com.nosql.chat.model;

import java.time.Instant;
import java.util.UUID;

public record ConversaUsuario(
        UUID userId,
        UUID conversaId,
        String titulo,
        String tipo,
        String ultimaMensagem,
        Instant dataUltimaMensagem
) {
}

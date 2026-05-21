package com.nosql.chat.model;

import java.time.Instant;
import java.util.UUID;

public record Mensagem(
        UUID conversaId,
        UUID mensagemId,
        UUID autorId,
        String autorUsername,
        String conteudo,
        boolean editada,
        int lidaPorCount,
        Instant dataEnvio
) {
}

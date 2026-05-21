package com.nosql.chat.repository;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.Row;
import com.nosql.chat.model.Participante;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class ParticipanteRepository {
    private final CqlSession session = CassandraConnection.getSession();

    public Participante adicionar(UUID conversaId, UUID userId, String username) {
        Participante participante = new Participante(conversaId, userId, username, Instant.now(), null);
        String cql = "INSERT INTO chat_tempo_real.participantes_por_conversa (conversa_id, user_id, username, data_entrada, ultima_leitura) VALUES (?, ?, ?, ?, ?)";
        CqlLogger.log(cql + " | conversa_id=" + conversaId + ", user_id=" + userId);
        session.execute(cql, conversaId, userId, username, participante.dataEntrada(), participante.ultimaLeitura());
        return participante;
    }

    public List<Participante> listar(UUID conversaId) {
        String cql = "SELECT conversa_id, user_id, username, data_entrada, ultima_leitura FROM chat_tempo_real.participantes_por_conversa WHERE conversa_id = ?";
        CqlLogger.log(cql + " | conversa_id=" + conversaId);
        List<Participante> participantes = new ArrayList<>();
        session.execute(cql, conversaId).forEach(row -> participantes.add(map(row)));
        return participantes;
    }

    public void marcarComoLida(UUID conversaId, UUID userId, Instant leitura) {
        String cql = "UPDATE chat_tempo_real.participantes_por_conversa SET ultima_leitura = ? WHERE conversa_id = ? AND user_id = ?";
        CqlLogger.log(cql + " | conversa_id=" + conversaId + ", user_id=" + userId);
        session.execute(cql, leitura, conversaId, userId);
    }

    public void remover(UUID conversaId, UUID userId) {
        String cql = "DELETE FROM chat_tempo_real.participantes_por_conversa WHERE conversa_id = ? AND user_id = ?";
        CqlLogger.log(cql + " | conversa_id=" + conversaId + ", user_id=" + userId);
        session.execute(cql, conversaId, userId);
    }

    private Participante map(Row row) {
        return new Participante(
                row.getUuid("conversa_id"),
                row.getUuid("user_id"),
                row.getString("username"),
                row.getInstant("data_entrada"),
                row.getInstant("ultima_leitura")
        );
    }
}

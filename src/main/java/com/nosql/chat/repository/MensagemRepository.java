package com.nosql.chat.repository;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.Row;
import com.datastax.oss.driver.api.core.uuid.Uuids;
import com.nosql.chat.model.Mensagem;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class MensagemRepository {
    private final CqlSession session = CassandraConnection.getSession();

    public Mensagem enviar(UUID conversaId, UUID autorId, String autorUsername, String conteudo) {
        Mensagem mensagem = new Mensagem(conversaId, Uuids.timeBased(), autorId, autorUsername, conteudo, false, 0, Instant.now());
        String cql = "INSERT INTO chat_tempo_real.mensagens_por_conversa (conversa_id, mensagem_id, autor_id, autor_username, conteudo, editada, lida_por_count, data_envio) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        CqlLogger.log(cql + " | conversa_id=" + conversaId + ", mensagem_id=" + mensagem.mensagemId());
        session.execute(cql, conversaId, mensagem.mensagemId(), autorId, autorUsername, conteudo, false, 0, mensagem.dataEnvio());
        return mensagem;
    }

    public List<Mensagem> listar(UUID conversaId) {
        String cql = "SELECT conversa_id, mensagem_id, autor_id, autor_username, conteudo, editada, lida_por_count, data_envio FROM chat_tempo_real.mensagens_por_conversa WHERE conversa_id = ?";
        CqlLogger.log(cql + " | conversa_id=" + conversaId);
        List<Mensagem> mensagens = new ArrayList<>();
        session.execute(cql, conversaId).forEach(row -> mensagens.add(map(row)));
        return mensagens;
    }

    public Optional<Mensagem> buscar(UUID conversaId, UUID mensagemId) {
        String cql = "SELECT conversa_id, mensagem_id, autor_id, autor_username, conteudo, editada, lida_por_count, data_envio FROM chat_tempo_real.mensagens_por_conversa WHERE conversa_id = ? AND mensagem_id = ?";
        CqlLogger.log(cql + " | conversa_id=" + conversaId + ", mensagem_id=" + mensagemId);
        Row row = session.execute(cql, conversaId, mensagemId).one();
        return row == null ? Optional.empty() : Optional.of(map(row));
    }

    public Mensagem editar(UUID conversaId, UUID mensagemId, String conteudo) {
        String cql = "UPDATE chat_tempo_real.mensagens_por_conversa SET conteudo = ?, editada = ? WHERE conversa_id = ? AND mensagem_id = ?";
        CqlLogger.log(cql + " | conversa_id=" + conversaId + ", mensagem_id=" + mensagemId);
        session.execute(cql, conteudo, true, conversaId, mensagemId);
        return buscar(conversaId, mensagemId).orElseThrow(() -> new IllegalArgumentException("Mensagem não encontrada."));
    }

    public Mensagem atualizarLeituras(UUID conversaId, UUID mensagemId, int total) {
        String cql = "UPDATE chat_tempo_real.mensagens_por_conversa SET lida_por_count = ? WHERE conversa_id = ? AND mensagem_id = ?";
        CqlLogger.log(cql + " | conversa_id=" + conversaId + ", mensagem_id=" + mensagemId + ", lida_por_count=" + total);
        session.execute(cql, total, conversaId, mensagemId);
        return buscar(conversaId, mensagemId).orElseThrow(() -> new IllegalArgumentException("Mensagem não encontrada."));
    }

    public void deletar(UUID conversaId, UUID mensagemId) {
        String cql = "DELETE FROM chat_tempo_real.mensagens_por_conversa WHERE conversa_id = ? AND mensagem_id = ?";
        CqlLogger.log(cql + " | conversa_id=" + conversaId + ", mensagem_id=" + mensagemId);
        session.execute(cql, conversaId, mensagemId);
    }

    private Mensagem map(Row row) {
        return new Mensagem(
                row.getUuid("conversa_id"),
                row.getUuid("mensagem_id"),
                row.getUuid("autor_id"),
                row.getString("autor_username"),
                row.getString("conteudo"),
                row.getBoolean("editada"),
                row.getInt("lida_por_count"),
                row.getInstant("data_envio")
        );
    }
}

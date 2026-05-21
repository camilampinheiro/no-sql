package com.nosql.chat.repository;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.Row;
import com.nosql.chat.model.Conversa;
import com.nosql.chat.model.ConversaUsuario;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class ConversaRepository {
    private final CqlSession session = CassandraConnection.getSession();

    public Conversa criar(String titulo, String tipo) {
        Conversa conversa = new Conversa(UUID.randomUUID(), titulo, tipo, Instant.now());
        String cql = "INSERT INTO chat_tempo_real.conversas (conversa_id, titulo, tipo, data_criacao) VALUES (?, ?, ?, ?)";
        CqlLogger.log(cql + " | " + conversa);
        session.execute(cql, conversa.conversaId(), conversa.titulo(), conversa.tipo(), conversa.dataCriacao());
        return conversa;
    }

    public Optional<Conversa> buscar(UUID conversaId) {
        String cql = "SELECT conversa_id, titulo, tipo, data_criacao FROM chat_tempo_real.conversas WHERE conversa_id = ?";
        CqlLogger.log(cql + " | conversa_id=" + conversaId);
        Row row = session.execute(cql, conversaId).one();
        return row == null ? Optional.empty() : Optional.of(mapConversa(row));
    }

    public List<Conversa> listar() {
        String cql = "SELECT conversa_id, titulo, tipo, data_criacao FROM chat_tempo_real.conversas";
        CqlLogger.log(cql);
        List<Conversa> conversas = new ArrayList<>();
        session.execute(cql).forEach(row -> conversas.add(mapConversa(row)));
        return conversas;
    }

    public Conversa atualizar(UUID conversaId, String titulo) {
        Conversa atual = buscar(conversaId).orElseThrow(() -> new IllegalArgumentException("Conversa não encontrada."));
        String novoTitulo = titulo == null || titulo.isBlank() ? atual.titulo() : titulo;
        String cql = "UPDATE chat_tempo_real.conversas SET titulo = ? WHERE conversa_id = ?";
        CqlLogger.log(cql + " | conversa_id=" + conversaId);
        session.execute(cql, novoTitulo, conversaId);
        return new Conversa(conversaId, novoTitulo, atual.tipo(), atual.dataCriacao());
    }

    public void deletar(UUID conversaId) {
        String cql = "DELETE FROM chat_tempo_real.conversas WHERE conversa_id = ?";
        CqlLogger.log(cql + " | conversa_id=" + conversaId);
        session.execute(cql, conversaId);
    }

    public void inserirConversaDoUsuario(UUID userId, Conversa conversa, String ultimaMensagem, Instant dataUltimaMensagem) {
        String cql = "INSERT INTO chat_tempo_real.conversas_por_usuario (user_id, conversa_id, titulo, tipo, ultima_mensagem, data_ultima_mensagem) VALUES (?, ?, ?, ?, ?, ?)";
        CqlLogger.log(cql + " | user_id=" + userId + ", conversa_id=" + conversa.conversaId());
        session.execute(cql, userId, conversa.conversaId(), conversa.titulo(), conversa.tipo(), ultimaMensagem, dataUltimaMensagem);
    }

    public List<ConversaUsuario> listarPorUsuario(UUID userId) {
        String cql = "SELECT user_id, conversa_id, titulo, tipo, ultima_mensagem, data_ultima_mensagem FROM chat_tempo_real.conversas_por_usuario WHERE user_id = ?";
        CqlLogger.log(cql + " | user_id=" + userId);
        List<ConversaUsuario> conversas = new ArrayList<>();
        session.execute(cql, userId).forEach(row -> conversas.add(new ConversaUsuario(
                row.getUuid("user_id"),
                row.getUuid("conversa_id"),
                row.getString("titulo"),
                row.getString("tipo"),
                row.getString("ultima_mensagem"),
                row.getInstant("data_ultima_mensagem")
        )));
        conversas.sort((a, b) -> nullSafe(b.dataUltimaMensagem()).compareTo(nullSafe(a.dataUltimaMensagem())));
        return conversas;
    }

    public void atualizarResumoUsuario(UUID userId, UUID conversaId, String ultimaMensagem, Instant dataUltimaMensagem) {
        String cql = "UPDATE chat_tempo_real.conversas_por_usuario SET ultima_mensagem = ?, data_ultima_mensagem = ? WHERE user_id = ? AND conversa_id = ?";
        CqlLogger.log(cql + " | user_id=" + userId + ", conversa_id=" + conversaId);
        session.execute(cql, ultimaMensagem, dataUltimaMensagem, userId, conversaId);
    }

    public void removerConversaDoUsuario(UUID userId, UUID conversaId) {
        String cql = "DELETE FROM chat_tempo_real.conversas_por_usuario WHERE user_id = ? AND conversa_id = ?";
        CqlLogger.log(cql + " | user_id=" + userId + ", conversa_id=" + conversaId);
        session.execute(cql, userId, conversaId);
    }

    private Conversa mapConversa(Row row) {
        return new Conversa(row.getUuid("conversa_id"), row.getString("titulo"), row.getString("tipo"), row.getInstant("data_criacao"));
    }

    private Instant nullSafe(Instant instant) {
        return instant == null ? Instant.EPOCH : instant;
    }
}

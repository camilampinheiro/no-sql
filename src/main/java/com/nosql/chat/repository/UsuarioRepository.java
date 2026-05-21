package com.nosql.chat.repository;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.Row;
import com.nosql.chat.model.Usuario;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class UsuarioRepository {
    private final CqlSession session = CassandraConnection.getSession();

    public Usuario criar(String username, String nomeCompleto, String email, String status) {
        Usuario usuario = new Usuario(UUID.randomUUID(), username, nomeCompleto, email, status, Instant.now());
        String cql = "INSERT INTO chat_tempo_real.usuarios (user_id, username, nome_completo, email, status, data_criacao) VALUES (?, ?, ?, ?, ?, ?)";
        CqlLogger.log(cql + " | " + usuario);
        session.execute(cql, usuario.userId(), usuario.username(), usuario.nomeCompleto(), usuario.email(), usuario.status(), usuario.dataCriacao());
        return usuario;
    }

    public List<Usuario> listar() {
        String cql = "SELECT user_id, username, nome_completo, email, status, data_criacao FROM chat_tempo_real.usuarios";
        CqlLogger.log(cql);
        List<Usuario> usuarios = new ArrayList<>();
        session.execute(cql).forEach(row -> usuarios.add(map(row)));
        return usuarios;
    }

    public Optional<Usuario> buscar(UUID userId) {
        String cql = "SELECT user_id, username, nome_completo, email, status, data_criacao FROM chat_tempo_real.usuarios WHERE user_id = ?";
        CqlLogger.log(cql + " | user_id=" + userId);
        Row row = session.execute(cql, userId).one();
        return row == null ? Optional.empty() : Optional.of(map(row));
    }

    public Usuario atualizar(UUID userId, String nomeCompleto, String status) {
        Usuario atual = buscar(userId).orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado."));
        String novoNome = nomeCompleto == null || nomeCompleto.isBlank() ? atual.nomeCompleto() : nomeCompleto;
        String novoStatus = status == null || status.isBlank() ? atual.status() : status;
        String cql = "UPDATE chat_tempo_real.usuarios SET nome_completo = ?, status = ? WHERE user_id = ?";
        CqlLogger.log(cql + " | user_id=" + userId);
        session.execute(cql, novoNome, novoStatus, userId);
        return new Usuario(userId, atual.username(), novoNome, atual.email(), novoStatus, atual.dataCriacao());
    }

    public void deletar(UUID userId) {
        String cql = "DELETE FROM chat_tempo_real.usuarios WHERE user_id = ?";
        CqlLogger.log(cql + " | user_id=" + userId);
        session.execute(cql, userId);
    }

    private Usuario map(Row row) {
        return new Usuario(
                row.getUuid("user_id"),
                row.getString("username"),
                row.getString("nome_completo"),
                row.getString("email"),
                row.getString("status"),
                row.getInstant("data_criacao")
        );
    }
}

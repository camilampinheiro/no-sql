package com.nosql.chat.service;

import com.nosql.chat.model.*;
import com.nosql.chat.repository.ConversaRepository;
import com.nosql.chat.repository.MensagemRepository;
import com.nosql.chat.repository.ParticipanteRepository;
import com.nosql.chat.repository.UsuarioRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class ChatService {
    private final UsuarioRepository usuarios = new UsuarioRepository();
    private final ConversaRepository conversas = new ConversaRepository();
    private final ParticipanteRepository participantes = new ParticipanteRepository();
    private final MensagemRepository mensagens = new MensagemRepository();

    public Usuario criarUsuario(String username, String nomeCompleto, String email, String status) {
        validarTexto(username, "username");
        validarTexto(nomeCompleto, "nomeCompleto");
        validarTexto(email, "email");
        return usuarios.criar(username, nomeCompleto, email, status == null || status.isBlank() ? "online" : status);
    }

    public List<Usuario> listarUsuarios() {
        return usuarios.listar();
    }

    public Usuario atualizarUsuario(UUID userId, String nomeCompleto, String status) {
        return usuarios.atualizar(userId, nomeCompleto, status);
    }

    public void deletarUsuario(UUID userId) {
        usuarios.buscar(userId).orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado."));
        usuarios.deletar(userId);
    }

    public Conversa criarConversa(String titulo, String tipo, List<UUID> participanteIds) {
        validarTexto(titulo, "titulo");
        Conversa conversa = conversas.criar(titulo, tipo == null || tipo.isBlank() ? "grupo" : tipo);
        for (UUID userId : participanteIds) {
            adicionarParticipante(conversa.conversaId(), userId);
        }
        return conversa;
    }

    public List<Conversa> listarConversas() {
        return conversas.listar();
    }

    public List<ConversaUsuario> listarConversasDoUsuario(UUID userId) {
        return conversas.listarPorUsuario(userId);
    }

    public Conversa atualizarConversa(UUID conversaId, String titulo) {
        Conversa atualizada = conversas.atualizar(conversaId, titulo);
        for (Participante participante : participantes.listar(conversaId)) {
            conversas.inserirConversaDoUsuario(participante.userId(), atualizada, "Título atualizado", Instant.now());
        }
        return atualizada;
    }

    public void deletarConversa(UUID conversaId) {
        conversas.buscar(conversaId).orElseThrow(() -> new IllegalArgumentException("Conversa não encontrada."));
        for (Participante participante : participantes.listar(conversaId)) {
            conversas.removerConversaDoUsuario(participante.userId(), conversaId);
            participantes.remover(conversaId, participante.userId());
        }
        conversas.deletar(conversaId);
    }

    public Participante adicionarParticipante(UUID conversaId, UUID userId) {
        Conversa conversa = conversas.buscar(conversaId).orElseThrow(() -> new IllegalArgumentException("Conversa não encontrada."));
        Usuario usuario = usuarios.buscar(userId).orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado."));
        Participante participante = participantes.adicionar(conversaId, userId, usuario.username());
        conversas.inserirConversaDoUsuario(userId, conversa, "Conversa criada", conversa.dataCriacao());
        return participante;
    }

    public List<Participante> listarParticipantes(UUID conversaId) {
        return participantes.listar(conversaId);
    }

    public void removerParticipante(UUID conversaId, UUID userId) {
        participantes.remover(conversaId, userId);
        conversas.removerConversaDoUsuario(userId, conversaId);
    }

    public Mensagem enviarMensagem(UUID conversaId, UUID autorId, String conteudo) {
        Conversa conversa = conversas.buscar(conversaId).orElseThrow(() -> new IllegalArgumentException("Conversa não encontrada."));
        Usuario autor = usuarios.buscar(autorId).orElseThrow(() -> new IllegalArgumentException("Autor não encontrado."));
        validarTexto(conteudo, "conteudo");
        Mensagem mensagem = mensagens.enviar(conversaId, autorId, autor.username(), conteudo);
        for (Participante participante : participantes.listar(conversaId)) {
            conversas.atualizarResumoUsuario(participante.userId(), conversaId, autor.username() + ": " + conteudo, mensagem.dataEnvio());
        }
        if (participantes.listar(conversaId).isEmpty()) {
            conversas.inserirConversaDoUsuario(autorId, conversa, autor.username() + ": " + conteudo, mensagem.dataEnvio());
        }
        return mensagem;
    }

    public List<Mensagem> listarMensagens(UUID conversaId) {
        return mensagens.listar(conversaId);
    }

    public Mensagem editarMensagem(UUID conversaId, UUID mensagemId, String conteudo) {
        validarTexto(conteudo, "conteudo");
        return mensagens.editar(conversaId, mensagemId, conteudo);
    }

    public Mensagem marcarComoLida(UUID conversaId, UUID mensagemId, UUID userId) {
        Mensagem atual = mensagens.buscar(conversaId, mensagemId).orElseThrow(() -> new IllegalArgumentException("Mensagem não encontrada."));
        participantes.marcarComoLida(conversaId, userId, Instant.now());
        return mensagens.atualizarLeituras(conversaId, mensagemId, atual.lidaPorCount() + 1);
    }

    public void deletarMensagem(UUID conversaId, UUID mensagemId) {
        mensagens.buscar(conversaId, mensagemId).orElseThrow(() -> new IllegalArgumentException("Mensagem não encontrada."));
        mensagens.deletar(conversaId, mensagemId);
    }

    private void validarTexto(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("Campo obrigatório: " + campo);
        }
    }
}

package com.nosql.chat.api;

import com.nosql.chat.model.*;
import com.nosql.chat.repository.CqlLogger;
import com.nosql.chat.service.ChatService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class ApiHandler implements HttpHandler {
    private final ChatService service;

    public ApiHandler(ChatService service) {
        this.service = service;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
            exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                send(exchange, 204, "", "application/json");
                return;
            }
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();
            if ("/".equals(path) && "GET".equals(method)) {
                serveIndex(exchange);
                return;
            }
            if (path.startsWith("/api/")) {
                handleApi(exchange, method, path);
                return;
            }
            json(exchange, 404, erro("Rota não encontrada."));
        } catch (IllegalArgumentException e) {
            json(exchange, 400, erro(e.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            json(exchange, 500, erro("Erro interno: " + e.getMessage()));
        }
    }

    private void handleApi(HttpExchange exchange, String method, String path) throws IOException {
        String[] parts = path.split("/");
        if ("/api/logs".equals(path) && "GET".equals(method)) {
            json(exchange, 200, "{\"logs\":" + arrayStrings(CqlLogger.listar()) + "}");
            return;
        }

        if ("/api/usuarios".equals(path) && "GET".equals(method)) {
            json(exchange, 200, usuariosJson(service.listarUsuarios()));
            return;
        }
        if ("/api/usuarios".equals(path) && "POST".equals(method)) {
            String body = body(exchange);
            json(exchange, 201, usuarioJson(service.criarUsuario(campo(body, "username"), campo(body, "nomeCompleto"), campo(body, "email"), campo(body, "status"))));
            return;
        }
        if (parts.length == 4 && "usuarios".equals(parts[2])) {
            UUID userId = uuid(parts[3]);
            if ("PUT".equals(method)) {
                String body = body(exchange);
                json(exchange, 200, usuarioJson(service.atualizarUsuario(userId, campo(body, "nomeCompleto"), campo(body, "status"))));
                return;
            }
            if ("DELETE".equals(method)) {
                service.deletarUsuario(userId);
                json(exchange, 200, ok("Usuário deletado."));
                return;
            }
        }

        if ("/api/conversas".equals(path) && "GET".equals(method)) {
            json(exchange, 200, conversasJson(service.listarConversas()));
            return;
        }
        if ("/api/conversas".equals(path) && "POST".equals(method)) {
            String body = body(exchange);
            json(exchange, 201, conversaJson(service.criarConversa(campo(body, "titulo"), campo(body, "tipo"), uuidArray(campo(body, "participantes")))));
            return;
        }
        if (parts.length == 4 && "conversas".equals(parts[2])) {
            UUID conversaId = uuid(parts[3]);
            if ("PUT".equals(method)) {
                json(exchange, 200, conversaJson(service.atualizarConversa(conversaId, campo(body(exchange), "titulo"))));
                return;
            }
            if ("DELETE".equals(method)) {
                service.deletarConversa(conversaId);
                json(exchange, 200, ok("Conversa deletada."));
                return;
            }
        }
        if (parts.length == 5 && "usuarios".equals(parts[2]) && "conversas".equals(parts[4]) && "GET".equals(method)) {
            json(exchange, 200, conversasUsuarioJson(service.listarConversasDoUsuario(uuid(parts[3]))));
            return;
        }

        if ("/api/participantes".equals(path) && "POST".equals(method)) {
            String body = body(exchange);
            json(exchange, 201, participanteJson(service.adicionarParticipante(uuid(campo(body, "conversaId")), uuid(campo(body, "userId")))));
            return;
        }
        if (parts.length == 4 && "participantes".equals(parts[2]) && "GET".equals(method)) {
            json(exchange, 200, participantesJson(service.listarParticipantes(uuid(parts[3]))));
            return;
        }
        if (parts.length == 5 && "participantes".equals(parts[2]) && "DELETE".equals(method)) {
            service.removerParticipante(uuid(parts[3]), uuid(parts[4]));
            json(exchange, 200, ok("Participante removido."));
            return;
        }

        if ("/api/mensagens".equals(path) && "POST".equals(method)) {
            String body = body(exchange);
            json(exchange, 201, mensagemJson(service.enviarMensagem(uuid(campo(body, "conversaId")), uuid(campo(body, "autorId")), campo(body, "conteudo"))));
            return;
        }
        if (parts.length == 4 && "mensagens".equals(parts[2]) && "GET".equals(method)) {
            json(exchange, 200, mensagensJson(service.listarMensagens(uuid(parts[3]))));
            return;
        }
        if (parts.length == 5 && "mensagens".equals(parts[2])) {
            UUID conversaId = uuid(parts[3]);
            UUID mensagemId = uuid(parts[4]);
            if ("PUT".equals(method)) {
                json(exchange, 200, mensagemJson(service.editarMensagem(conversaId, mensagemId, campo(body(exchange), "conteudo"))));
                return;
            }
            if ("DELETE".equals(method)) {
                service.deletarMensagem(conversaId, mensagemId);
                json(exchange, 200, ok("Mensagem deletada."));
                return;
            }
        }
        if (parts.length == 6 && "mensagens".equals(parts[2]) && "lida".equals(parts[5]) && "PUT".equals(method)) {
            String body = body(exchange);
            json(exchange, 200, mensagemJson(service.marcarComoLida(uuid(parts[3]), uuid(parts[4]), uuid(campo(body, "userId")))));
            return;
        }

        json(exchange, 404, erro("Endpoint não encontrado."));
    }

    private void serveIndex(HttpExchange exchange) throws IOException {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("web/index.html")) {
            if (input == null) {
                json(exchange, 404, erro("index.html não encontrado."));
                return;
            }
            send(exchange, 200, new String(input.readAllBytes(), StandardCharsets.UTF_8), "text/html; charset=utf-8");
        }
    }

    private String body(HttpExchange exchange) throws IOException {
        return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private String campo(String json, String nome) {
        Pattern pattern = Pattern.compile("\"" + Pattern.quote(nome) + "\"\\s*:\\s*(?:\"((?:\\\\.|[^\"])*)\"|\\[((?:\"(?:\\\\.|[^\"])*\"\\s*,?\\s*)*)\\])");
        Matcher matcher = pattern.matcher(json);
        if (!matcher.find()) {
            return "";
        }
        String valor = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
        return unescape(valor == null ? "" : valor);
    }

    private List<UUID> uuidArray(String valor) {
        List<UUID> ids = new ArrayList<>();
        Matcher matcher = Pattern.compile("\"([^\"]+)\"").matcher(valor);
        while (matcher.find()) {
            ids.add(uuid(matcher.group(1)));
        }
        return ids;
    }

    private UUID uuid(String valor) {
        try {
            return UUID.fromString(valor);
        } catch (Exception e) {
            throw new IllegalArgumentException("UUID inválido: " + valor);
        }
    }

    private void json(HttpExchange exchange, int status, String json) throws IOException {
        send(exchange, status, json, "application/json; charset=utf-8");
    }

    private void send(HttpExchange exchange, int status, String content, String contentType) throws IOException {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    private String usuariosJson(List<Usuario> usuarios) {
        return usuarios.stream().map(this::usuarioJson).collect(Collectors.joining(",", "[", "]"));
    }

    private String usuarioJson(Usuario u) {
        return "{\"userId\":\"" + u.userId() + "\",\"username\":\"" + esc(u.username()) + "\",\"nomeCompleto\":\"" + esc(u.nomeCompleto()) + "\",\"email\":\"" + esc(u.email()) + "\",\"status\":\"" + esc(u.status()) + "\",\"dataCriacao\":\"" + u.dataCriacao() + "\"}";
    }

    private String conversasJson(List<Conversa> conversas) {
        return conversas.stream().map(this::conversaJson).collect(Collectors.joining(",", "[", "]"));
    }

    private String conversaJson(Conversa c) {
        return "{\"conversaId\":\"" + c.conversaId() + "\",\"titulo\":\"" + esc(c.titulo()) + "\",\"tipo\":\"" + esc(c.tipo()) + "\",\"dataCriacao\":\"" + c.dataCriacao() + "\"}";
    }

    private String conversasUsuarioJson(List<ConversaUsuario> conversas) {
        return conversas.stream().map(c -> "{\"userId\":\"" + c.userId() + "\",\"conversaId\":\"" + c.conversaId() + "\",\"titulo\":\"" + esc(c.titulo()) + "\",\"tipo\":\"" + esc(c.tipo()) + "\",\"ultimaMensagem\":\"" + esc(c.ultimaMensagem()) + "\",\"dataUltimaMensagem\":\"" + c.dataUltimaMensagem() + "\"}").collect(Collectors.joining(",", "[", "]"));
    }

    private String participantesJson(List<Participante> participantes) {
        return participantes.stream().map(this::participanteJson).collect(Collectors.joining(",", "[", "]"));
    }

    private String participanteJson(Participante p) {
        return "{\"conversaId\":\"" + p.conversaId() + "\",\"userId\":\"" + p.userId() + "\",\"username\":\"" + esc(p.username()) + "\",\"dataEntrada\":\"" + p.dataEntrada() + "\",\"ultimaLeitura\":\"" + p.ultimaLeitura() + "\"}";
    }

    private String mensagensJson(List<Mensagem> mensagens) {
        return mensagens.stream().map(this::mensagemJson).collect(Collectors.joining(",", "[", "]"));
    }

    private String mensagemJson(Mensagem m) {
        return "{\"conversaId\":\"" + m.conversaId() + "\",\"mensagemId\":\"" + m.mensagemId() + "\",\"autorId\":\"" + m.autorId() + "\",\"autorUsername\":\"" + esc(m.autorUsername()) + "\",\"conteudo\":\"" + esc(m.conteudo()) + "\",\"editada\":" + m.editada() + ",\"lidaPorCount\":" + m.lidaPorCount() + ",\"dataEnvio\":\"" + m.dataEnvio() + "\"}";
    }

    private String arrayStrings(List<String> valores) {
        return valores.stream().map(v -> "\"" + esc(v) + "\"").collect(Collectors.joining(",", "[", "]"));
    }

    private String ok(String mensagem) {
        return "{\"ok\":true,\"mensagem\":\"" + esc(mensagem) + "\"}";
    }

    private String erro(String mensagem) {
        return "{\"ok\":false,\"erro\":\"" + esc(mensagem) + "\"}";
    }

    private String esc(String valor) {
        if (valor == null || "null".equals(valor)) {
            return "";
        }
        return valor.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
    }

    private String unescape(String valor) {
        return valor.replace("\\\"", "\"").replace("\\n", "\n").replace("\\r", "\r").replace("\\t", "\t").replace("\\\\", "\\");
    }
}

package com.nosql.chat;

import com.nosql.chat.api.ApiHandler;
import com.nosql.chat.repository.CassandraConnection;
import com.nosql.chat.service.ChatService;
import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

public class App {
    public static void main(String[] args) throws Exception {
        CassandraConnection.getSession();

        int porta = 8080;
        HttpServer server = HttpServer.create(new InetSocketAddress(porta), 0);
        ApiHandler handler = new ApiHandler(new ChatService());
        server.createContext("/", handler);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop(0);
            CassandraConnection.close();
        }));

        System.out.println("Chat em tempo real iniciado em http://localhost:" + porta);
        System.out.println("Pressione Ctrl+C para encerrar.");
    }
}

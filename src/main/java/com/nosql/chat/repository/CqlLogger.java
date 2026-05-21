package com.nosql.chat.repository;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public final class CqlLogger {
    private static final int LIMITE = 120;
    private static final Deque<String> LOGS = new ArrayDeque<>();

    private CqlLogger() {
    }

    public static synchronized void log(String cql) {
        String linha = Instant.now() + " | " + cql;
        System.out.println("[CQL] " + linha);
        LOGS.addFirst(linha);
        while (LOGS.size() > LIMITE) {
            LOGS.removeLast();
        }
    }

    public static synchronized List<String> listar() {
        return new ArrayList<>(LOGS);
    }
}

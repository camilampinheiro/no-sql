package com.nosql.chat.repository;

import com.datastax.oss.driver.api.core.CqlSession;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

public final class CassandraConnection {
    private static CqlSession session;

    private CassandraConnection() {
    }

    public static synchronized CqlSession getSession() {
        if (session == null) {
            session = conectarComTentativas();
            inicializarSchema();
        }
        return session;
    }

    private static CqlSession conectarComTentativas() {
        int tentativas = 24;
        for (int tentativa = 1; tentativa <= tentativas; tentativa++) {
            try {
                System.out.println("Tentando conectar ao Cassandra em 127.0.0.1:9042... tentativa " + tentativa + "/" + tentativas);
                return CqlSession.builder()
                        .addContactPoint(new InetSocketAddress("127.0.0.1", 9042))
                        .withLocalDatacenter("datacenter1")
                        .build();
            } catch (RuntimeException e) {
                if (tentativa == tentativas) {
                    throw e;
                }
                System.out.println("Cassandra ainda não está pronto. Aguardando 5 segundos...");
                try {
                    Thread.sleep(5000);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Inicialização interrompida enquanto aguardava o Cassandra.", interrupted);
                }
            }
        }
        throw new IllegalStateException("Não foi possível conectar ao Cassandra.");
    }

    private static void inicializarSchema() {
        try (InputStream input = CassandraConnection.class.getClassLoader().getResourceAsStream("schema.cql")) {
            if (input == null) {
                throw new IllegalStateException("Arquivo schema.cql não encontrado em resources.");
            }
            String schema = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))
                    .lines()
                    .collect(Collectors.joining("\n"));

            for (String comando : schema.split(";")) {
                String cql = comando.strip();
                if (!cql.isBlank()) {
                    CqlLogger.log(cql + ";");
                    session.execute(cql);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Erro ao inicializar schema no Cassandra: " + e.getMessage(), e);
        }
    }

    public static synchronized void close() {
        if (session != null) {
            session.close();
            session = null;
        }
    }
}

CREATE KEYSPACE IF NOT EXISTS chat_tempo_real
WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1};

CREATE TABLE IF NOT EXISTS chat_tempo_real.usuarios (
    user_id UUID PRIMARY KEY,
    username TEXT,
    nome_completo TEXT,
    email TEXT,
    status TEXT,
    data_criacao TIMESTAMP
);

CREATE INDEX IF NOT EXISTS ON chat_tempo_real.usuarios (username);

CREATE TABLE IF NOT EXISTS chat_tempo_real.conversas (
    conversa_id UUID PRIMARY KEY,
    titulo TEXT,
    tipo TEXT,
    data_criacao TIMESTAMP
);

CREATE TABLE IF NOT EXISTS chat_tempo_real.participantes_por_conversa (
    conversa_id UUID,
    user_id UUID,
    username TEXT,
    data_entrada TIMESTAMP,
    ultima_leitura TIMESTAMP,
    PRIMARY KEY (conversa_id, user_id)
);

CREATE TABLE IF NOT EXISTS chat_tempo_real.conversas_por_usuario (
    user_id UUID,
    conversa_id UUID,
    titulo TEXT,
    tipo TEXT,
    ultima_mensagem TEXT,
    data_ultima_mensagem TIMESTAMP,
    PRIMARY KEY (user_id, conversa_id)
);

CREATE TABLE IF NOT EXISTS chat_tempo_real.mensagens_por_conversa (
    conversa_id UUID,
    mensagem_id TIMEUUID,
    autor_id UUID,
    autor_username TEXT,
    conteudo TEXT,
    editada BOOLEAN,
    lida_por_count INT,
    data_envio TIMESTAMP,
    PRIMARY KEY (conversa_id, mensagem_id)
) WITH CLUSTERING ORDER BY (mensagem_id DESC);

# CRUD Chat em Tempo Real com Apache Cassandra

Projeto acadêmico em Java 17 com Apache Cassandra, DataStax Java Driver e servidor HTTP embutido. A aplicação demonstra um CRUD de chat em tempo real usando modelagem orientada a consultas, com mensagens armazenadas por conversa e conversas desnormalizadas por usuário.

## Requisitos

- Java 17 ou superior
- Maven 3.8 ou superior
- Docker e Docker Compose
- Porta `9042` livre para o Cassandra
- Porta `8080` livre para a aplicação web

## 1. Subir o Cassandra

Na raiz do projeto:

```bash
docker compose up -d
```

O Cassandra pode levar de 40 a 90 segundos para ficar pronto. Verifique:

```bash
docker compose ps
docker logs cassandra-nosql
```

Quando aparecer `Startup complete` nos logs, a porta CQL `9042` estará pronta. A aplicação Java também possui tentativas automáticas de conexão por cerca de 2 minutos.

## 2. Compilar e executar

```bash
mvn clean compile exec:java
```

Ao iniciar, a aplicação:

1. Conecta no Cassandra em `127.0.0.1:9042`.
2. Executa `src/main/resources/schema.cql`.
3. Sobe o servidor em `http://localhost:8080`.

## 3. Acessar a interface

Abra:

```text
http://localhost:8080
```

A tela possui:

- Usuários
- Conversas
- Participantes
- Mensagens
- Console CQL em tempo real

## 4. Roteiro rápido de CRUD para a demonstração

1. Em **Usuários**, crie três usuários, por exemplo `ana.chat`, `bruno.db` e `carla.ops`.
2. Em **Conversas**, crie uma conversa chamada `Grupo NoSQL` e selecione os participantes.
3. Em **Mensagens**, envie mensagens de usuários diferentes.
4. Liste as mensagens recentes da conversa e mostre que elas vêm ordenadas por tempo.
5. Em **Participantes**, liste quem está na conversa.
6. Atualize o status de um usuário.
7. Edite uma mensagem.
8. Marque uma mensagem como lida.
9. Delete uma mensagem.
10. Remova um participante ou delete a conversa.
11. Mostre o **Console CQL em tempo real** durante todas as operações.

## 5. Endpoints

```text
GET    /api/usuarios
POST   /api/usuarios
PUT    /api/usuarios/{id}
DELETE /api/usuarios/{id}

GET    /api/conversas
POST   /api/conversas
PUT    /api/conversas/{id}
DELETE /api/conversas/{id}
GET    /api/usuarios/{userId}/conversas

GET    /api/participantes/{conversaId}
POST   /api/participantes
DELETE /api/participantes/{conversaId}/{userId}

GET    /api/mensagens/{conversaId}
POST   /api/mensagens
PUT    /api/mensagens/{conversaId}/{mensagemId}
PUT    /api/mensagens/{conversaId}/{mensagemId}/lida
DELETE /api/mensagens/{conversaId}/{mensagemId}

GET    /api/logs
```

## 6. Modelagem Cassandra

O keyspace é `chat_tempo_real`.

Tabelas principais:

- `usuarios`: perfil básico do usuário.
- `conversas`: metadados da conversa.
- `participantes_por_conversa`: busca participantes de uma conversa.
- `conversas_por_usuario`: busca conversas de um usuário, duplicando resumo da última mensagem.
- `mensagens_por_conversa`: busca mensagens recentes por `conversa_id`, ordenadas por `TIMEUUID`.

O ponto central da apresentação é explicar que a tabela `mensagens_por_conversa` responde diretamente à query mais importante do chat:

```cql
SELECT * FROM chat_tempo_real.mensagens_por_conversa
WHERE conversa_id = ?;
```

## 7. Troubleshooting

### Erro: não foi possível conectar em 127.0.0.1:9042

O Cassandra ainda pode estar inicializando. Aguarde aparecer `Startup complete`:

```bash
docker logs cassandra-nosql
```

### Porta 9042 já está em uso

Outro Cassandra pode estar rodando. Pare o serviço antigo ou altere a porta no `docker-compose.yml`.

### Porta 8080 já está em uso

Altere a variável `porta` em `src/main/java/com/nosql/chat/App.java`.

### Dados antigos aparecem na demo

O volume Docker preserva dados. Para limpar tudo:

```bash
docker compose down -v
docker compose up -d
```

### O aviso `sun.misc.Unsafe` apareceu

Esse aviso vem de dependência interna do driver/DataStax em versões novas do Java. Ele não impede a execução do projeto.

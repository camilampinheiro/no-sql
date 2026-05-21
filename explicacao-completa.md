# Explicação Completa — Banco Orientado a Coluna, Apache Cassandra e Chat em Tempo Real

## 1. Introdução

Bancos de dados NoSQL surgiram para resolver problemas que se tornaram muito comuns em aplicações modernas: grande volume de dados, muitos acessos simultâneos, necessidade de baixa latência, distribuição geográfica e alta disponibilidade. Diferente dos bancos relacionais, que são excelentes para integridade transacional, normalização e consultas com `JOIN`, os bancos NoSQL costumam priorizar flexibilidade, escalabilidade horizontal e modelos de dados adaptados a padrões específicos de acesso.

Neste trabalho, o paradigma estudado é o **orientado a coluna**, mais especificamente o modelo conhecido como **wide column store**. O SGBD escolhido é o **Apache Cassandra**, um banco distribuído, sem arquitetura master/slave, criado para lidar com grandes volumes de escrita e leitura por chave de partição.

A aplicação prática escolhida é um **chat em tempo real**, semelhante a sistemas como WhatsApp, Discord, Telegram ou Slack. Essa escolha combina muito bem com Cassandra porque chats possuem algumas características naturais para esse tipo de banco: muitas mensagens sendo escritas continuamente, histórico de mensagens consultado por conversa, necessidade de alta disponibilidade e consultas previsíveis.

O ponto central do projeto é mostrar que, em Cassandra, a modelagem começa pelas consultas. No caso do chat, a principal pergunta é: **quais são as mensagens recentes desta conversa?**. A partir dessa pergunta, criamos uma tabela específica: `mensagens_por_conversa`.

## 2. O que é o paradigma orientado a coluna?

Em um banco relacional tradicional, pensamos em entidades normalizadas. Por exemplo:

```text
usuarios
  user_id
  username

conversas
  conversa_id
  titulo

participantes
  conversa_id
  user_id

mensagens
  mensagem_id
  conversa_id
  autor_id
  conteudo
```

Depois, para montar uma tela, usamos `JOIN` entre tabelas. Essa abordagem funciona muito bem para muitos sistemas, mas pode ficar cara em grande escala distribuída, principalmente quando a aplicação repete sempre as mesmas consultas.

No modelo wide column, a lógica muda. Criamos tabelas para responder consultas específicas. A tabela não representa apenas uma entidade abstrata; ela representa um caminho de leitura. Por exemplo:

```text
mensagens_por_conversa
  partition key: conversa_id
  clustering key: mensagem_id

conversas_por_usuario
  partition key: user_id
  clustering key: conversa_id

participantes_por_conversa
  partition key: conversa_id
  clustering key: user_id
```

Essa modelagem é orientada a perguntas:

- Quais mensagens existem em uma conversa?
- Quais conversas aparecem para um usuário?
- Quem participa de uma conversa?

Cada pergunta importante ganha uma tabela adequada.

## 3. Wide column store não é banco relacional virado de lado

O nome "orientado a coluna" pode confundir. Cassandra não é simplesmente um banco relacional que armazena colunas separadamente para analytics. Ele é um **wide column store**, isto é, organiza dados em partições largas, com colunas agrupadas por uma chave.

No relacional:

```text
Tabela mensagens
+-------------+-------------+----------+-------------------+
| mensagem_id | conversa_id | autor_id | conteudo          |
+-------------+-------------+----------+-------------------+
| 1           | c1          | u1       | oi                |
| 2           | c1          | u2       | tudo bem?         |
| 3           | c2          | u1       | reunião às 14h    |
+-------------+-------------+----------+-------------------+
```

No Cassandra, pensamos assim:

```text
Partition: conversa_id = c1
  mensagem_id=t3 | autor=ana   | conteudo="oi"
  mensagem_id=t2 | autor=bruno | conteudo="tudo bem?"

Partition: conversa_id = c2
  mensagem_id=t1 | autor=ana   | conteudo="reunião às 14h"
```

O objetivo é que a consulta mais comum acesse diretamente uma partição. No chat, isso significa ler o histórico de uma conversa sem juntar várias tabelas.

## 4. Conceitos fundamentais do Cassandra

### 4.1 Keyspace

O keyspace é como um agrupamento lógico de tabelas. No projeto, usamos:

```cql
CREATE KEYSPACE IF NOT EXISTS chat_tempo_real
WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1};
```

O fator de replicação 1 foi escolhido porque a aplicação roda localmente em Docker. Em produção, o ideal seria usar replicação maior e uma estratégia como `NetworkTopologyStrategy`.

### 4.2 Column Family

Em CQL, uma column family aparece como uma tabela. Ela é criada com `CREATE TABLE`, mas seu uso conceitual é diferente de uma tabela relacional. No projeto, `mensagens_por_conversa` é uma tabela criada para uma consulta específica: listar mensagens de uma conversa.

### 4.3 Partition Key

A partition key define onde os dados ficam no cluster. Ela é a chave usada pelo Cassandra para calcular o token e distribuir os dados pelos nós.

No projeto:

```cql
PRIMARY KEY (conversa_id, mensagem_id)
```

Em `mensagens_por_conversa`, `conversa_id` é a partition key. Todas as mensagens de uma conversa ficam agrupadas na mesma partição lógica.

### 4.4 Clustering Key

A clustering key ordena os dados dentro da partição. Em `mensagens_por_conversa`, `mensagem_id` é um `TIMEUUID`, que inclui informação temporal.

```cql
) WITH CLUSTERING ORDER BY (mensagem_id DESC);
```

Isso permite retornar mensagens recentes primeiro, que é exatamente o comportamento esperado em um chat.

### 4.5 Desnormalização

No Cassandra, desnormalizar não é gambiarra; é estratégia de modelagem. Dados podem ser duplicados para evitar leituras caras. No projeto, a conversa existe em `conversas`, mas também aparece em `conversas_por_usuario`. Essa duplicação permite listar rapidamente as conversas de cada usuário sem `JOIN`.

## 5. História do Apache Cassandra

O Apache Cassandra foi criado originalmente pelo Facebook em 2008 para resolver problemas de busca e mensagens em larga escala. Depois, o projeto foi doado para a Apache Software Foundation e passou a ser mantido como software livre.

O Cassandra combina ideias de dois sistemas importantes:

- **Amazon Dynamo**: distribuição, replicação, consistência eventual e arquitetura sem nó mestre.
- **Google Bigtable**: organização dos dados em famílias de colunas.

Essa combinação resultou em um banco distribuído, tolerante a falhas, escalável horizontalmente e eficiente para escrita.

## 6. Arquitetura do Cassandra

### 6.1 Peer-to-peer

Cassandra não possui master e slave. Todos os nós podem receber requisições. Quando um cliente envia uma operação, o nó que recebe pode atuar como coordenador.

```text
Cliente
  |
  v
Nó coordenador
  |------> réplica 1
  |------> réplica 2
  |------> réplica 3
```

Isso evita ponto único de falha. Em um chat, alta disponibilidade é importante porque os usuários esperam enviar e receber mensagens a qualquer momento.

### 6.2 Gossip Protocol

Os nós do Cassandra usam gossip para compartilhar informações sobre o estado do cluster. Eles informam uns aos outros quem está ativo, quem saiu, quais tokens pertencem a cada nó e outras informações operacionais.

Esse protocolo permite que o cluster funcione sem um controlador central. É uma forma distribuída de manter conhecimento sobre o estado do sistema.

### 6.3 Consistent Hashing

Cassandra usa hashing consistente para distribuir partições pelos nós. A partition key passa por uma função de hash e gera um token. Esse token determina em qual faixa do anel a partição ficará.

```text
conversa_id -> hash -> token -> nó responsável
```

No chat, isso significa que conversas diferentes podem ser distribuídas entre nós diferentes, dividindo carga.

### 6.4 Vnodes

Vnodes são nós virtuais. Eles dividem a responsabilidade de cada máquina em várias faixas menores de tokens. Isso ajuda no balanceamento e facilita a entrada de novos nós no cluster.

### 6.5 Replicação

Replicação define quantas cópias dos dados existem no cluster. Em produção, um chat poderia usar fator de replicação 3, garantindo que mensagens continuem disponíveis mesmo com falha de um nó.

### 6.6 Consistência ajustável

Cassandra permite escolher níveis de consistência. Alguns exemplos:

- `ONE`: uma réplica responde.
- `QUORUM`: maioria das réplicas responde.
- `ALL`: todas as réplicas respondem.

Em chat, muitas operações toleram consistência eventual. Por exemplo, a confirmação de leitura pode aparecer com pequeno atraso. Já operações mais sensíveis podem usar consistência mais forte.

## 7. Como Cassandra grava dados

A escrita no Cassandra é otimizada para alta taxa de inserção:

1. A mutação é registrada no **commit log**.
2. O dado é aplicado na **memtable**, em memória.
3. Quando a memtable cresce, ela é gravada em disco como **SSTable**.
4. SSTables são imutáveis.
5. A **compaction** reorganiza SSTables e remove dados obsoletos.

```text
Mensagem enviada
      |
      v
Commit log
      |
      v
Memtable
      |
      v
SSTable
      |
      v
Compaction
```

Esse desenho é excelente para chat, porque mensagens são escritas constantes e pequenas.

## 8. Deletes e tombstones

Quando um dado é deletado no Cassandra, ele não desaparece imediatamente do disco. O banco grava um **tombstone**, que é um marcador de exclusão. Isso é necessário em sistemas distribuídos porque as réplicas precisam saber que aquele dado foi removido.

Em chat, isso aparece quando apagamos mensagens. Se um sistema permitir apagar milhares de mensagens frequentemente, muitos tombstones podem prejudicar performance. Por isso, deletes em Cassandra precisam ser bem planejados.

## 9. CQL — Cassandra Query Language

CQL lembra SQL na sintaxe:

```cql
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
```

Inserir mensagem:

```cql
INSERT INTO chat_tempo_real.mensagens_por_conversa
(conversa_id, mensagem_id, autor_id, autor_username, conteudo, editada, lida_por_count, data_envio)
VALUES (?, ?, ?, ?, ?, ?, ?, ?);
```

Ler mensagens de uma conversa:

```cql
SELECT conversa_id, mensagem_id, autor_id, autor_username, conteudo, editada, lida_por_count, data_envio
FROM chat_tempo_real.mensagens_por_conversa
WHERE conversa_id = ?;
```

Editar mensagem:

```cql
UPDATE chat_tempo_real.mensagens_por_conversa
SET conteudo = ?, editada = ?
WHERE conversa_id = ? AND mensagem_id = ?;
```

Deletar mensagem:

```cql
DELETE FROM chat_tempo_real.mensagens_por_conversa
WHERE conversa_id = ? AND mensagem_id = ?;
```

O detalhe importante é que todas essas operações respeitam a partition key.

## 10. Empresas e usos reais

Cassandra é usado em ambientes que precisam lidar com volume, disponibilidade e distribuição. O Facebook foi a origem do projeto. Netflix, Apple, Uber, Instagram, Spotify, Discord e eBay aparecem frequentemente em materiais técnicos e estudos de caso sobre Cassandra.

Embora nem toda empresa use Cassandra para chat especificamente, o padrão técnico é parecido: muitos eventos, escrita constante, leitura por chave e necessidade de o sistema permanecer disponível.

## 11. Vantagens detalhadas

### 11.1 Escalabilidade horizontal

O cluster cresce com novos nós. Em um chat, isso é importante porque o número de mensagens pode aumentar muito rapidamente.

### 11.2 Alta disponibilidade

Como não há master, o sistema não depende de um nó central. Com replicação adequada, falhas parciais não derrubam toda a aplicação.

### 11.3 Escritas rápidas

Mensagens são essencialmente eventos. Cassandra é muito bom em gravar eventos em alta escala.

### 11.4 Leituras eficientes por partição

Se a consulta usa a partition key correta, Cassandra pode ser muito eficiente. No projeto, buscar mensagens por `conversa_id` é a leitura principal.

### 11.5 CQL

CQL facilita a apresentação porque os comandos parecem SQL. Isso ajuda a conectar a teoria com a prática.

## 12. Desvantagens detalhadas

### 12.1 Sem JOINs

Cassandra não faz JOIN. Por isso, a aplicação precisa manter tabelas desnormalizadas, como `conversas_por_usuario`.

### 12.2 Modelagem por query

É necessário conhecer as telas e consultas antes de modelar. Se amanhã a aplicação precisar de busca textual por conteúdo, uma nova solução será necessária.

### 12.3 Busca textual limitada

Pesquisar "mensagens que contêm Cassandra" em todas as conversas não é um bom caso para Cassandra puro. Para isso, o ideal seria integrar com Elasticsearch ou OpenSearch.

### 12.4 Tombstones

Deletes criam tombstones. Apagar mensagens em massa ou usar TTL sem planejamento pode prejudicar performance.

### 12.5 Consistência eventual

Confirmações de leitura, contadores e estados online podem divergir temporariamente entre usuários se a consistência for baixa.

## 13. Por que Cassandra combina com chat em tempo real?

Chat tem um padrão muito claro:

```text
Enviar mensagem -> escrever evento
Abrir conversa -> ler mensagens recentes
Abrir lista inicial -> ler conversas do usuário
Ver detalhes -> ler participantes da conversa
```

Essas consultas são previsíveis. Cassandra se destaca justamente quando as consultas são conhecidas.

A tabela mais importante é:

```cql
mensagens_por_conversa (
    conversa_id,
    mensagem_id,
    autor_id,
    autor_username,
    conteudo,
    data_envio,
    PRIMARY KEY (conversa_id, mensagem_id)
)
```

Com ela, a tela de mensagens faz uma leitura simples por `conversa_id`.

Também existe:

```cql
conversas_por_usuario (
    user_id,
    conversa_id,
    titulo,
    ultima_mensagem,
    data_ultima_mensagem,
    PRIMARY KEY (user_id, conversa_id)
)
```

Essa tabela evita o JOIN para montar a lista de conversas de um usuário.

## 14. Quando não usar Cassandra para chat

Cassandra não deve ser usado sozinho se o foco principal for:

- Busca textual avançada em mensagens.
- Relatórios analíticos complexos.
- Transações fortes envolvendo muitas tabelas.
- Baixo volume de dados, onde PostgreSQL resolveria com menos complexidade.
- Regras rígidas de consistência imediata para todos os estados.

Um sistema real poderia combinar Cassandra com Redis para presença online, Elasticsearch para busca, PostgreSQL para dados administrativos e Kafka para eventos.

## 15. Modelo de dados do projeto

### 15.1 `usuarios`

Guarda perfil básico:

- `user_id`
- `username`
- `nome_completo`
- `email`
- `status`
- `data_criacao`

Serve para criar, listar, atualizar e deletar usuários.

### 15.2 `conversas`

Guarda metadados da conversa:

- `conversa_id`
- `titulo`
- `tipo`
- `data_criacao`

Serve para criar, renomear e deletar conversas.

### 15.3 `participantes_por_conversa`

Responde:

```text
Quem participa desta conversa?
```

Usa:

```cql
PRIMARY KEY (conversa_id, user_id)
```

Isso permite listar participantes de uma conversa de forma direta.

### 15.4 `conversas_por_usuario`

Responde:

```text
Quais conversas aparecem para este usuário?
```

Essa tabela é desnormalizada. Ela guarda o resumo da última mensagem para facilitar a tela inicial do chat.

### 15.5 `mensagens_por_conversa`

Responde:

```text
Quais são as mensagens recentes desta conversa?
```

Usa:

```cql
PRIMARY KEY (conversa_id, mensagem_id)
WITH CLUSTERING ORDER BY (mensagem_id DESC)
```

Essa é a principal tabela do projeto. Ela demonstra claramente o uso de partition key e clustering key.

## 16. CRUD implementado

### Create

- Criar usuário.
- Criar conversa.
- Adicionar participante.
- Enviar mensagem.

### Read

- Listar usuários.
- Listar conversas.
- Listar conversas por usuário.
- Listar participantes por conversa.
- Listar mensagens por conversa.

### Update

- Atualizar nome/status do usuário.
- Renomear conversa.
- Editar mensagem.
- Marcar mensagem como lida.

### Delete

- Deletar usuário.
- Deletar conversa.
- Remover participante.
- Deletar mensagem.

## 17. Fluxo de funcionamento da aplicação

O fluxo da aplicação foi pensado para demonstrar Cassandra de forma visível durante a apresentação. A interface web chama endpoints HTTP implementados com `HttpServer`, sem framework externo. Cada endpoint chama a camada de serviço, que aplica regras simples de negócio, e depois chama os repositórios, onde ficam os comandos CQL.

Quando um usuário é criado, a aplicação executa um `INSERT` em `chat_tempo_real.usuarios`. Essa operação é simples e demonstra uma escrita direta por chave primária.

Quando uma conversa é criada, o processo é mais interessante. A aplicação cria uma linha em `conversas`, mas também insere participantes em `participantes_por_conversa` e cria linhas em `conversas_por_usuario`. Essa duplicação mostra uma ideia central do Cassandra: a escrita pode ser mais trabalhosa para que a leitura seja mais rápida.

Quando uma mensagem é enviada, a aplicação grava em `mensagens_por_conversa`. Depois atualiza o resumo da conversa para cada participante em `conversas_por_usuario`. Esse resumo permite que a tela inicial de um chat mostre algo como "Ana: até amanhã" sem precisar buscar a última mensagem com uma consulta adicional ou fazer `JOIN`.

O console CQL da interface consulta `/api/logs` periodicamente. Esse endpoint retorna os comandos registrados pela classe `CqlLogger`. Por isso, durante a demo, é possível mostrar o vínculo direto entre ação do usuário e operação no Cassandra.

## 18. Comparação com uma modelagem relacional

Em um banco relacional, uma modelagem comum para chat teria tabelas normalizadas:

```text
usuarios(user_id, username, email)
conversas(conversa_id, titulo)
participantes(conversa_id, user_id)
mensagens(mensagem_id, conversa_id, autor_id, conteudo)
leituras(mensagem_id, user_id, data_leitura)
```

Para montar a tela inicial do usuário, talvez fosse necessário juntar `participantes`, `conversas` e `mensagens`, ordenando pela última mensagem. Para montar o histórico, seria necessário buscar mensagens e juntar com usuários para mostrar nome do autor. Isso é perfeitamente possível em PostgreSQL ou MySQL, mas em escala muito alta os `JOINs` e ordenações podem se tornar caros.

Em Cassandra, a decisão é diferente. Criamos uma tabela para a tela inicial:

```text
conversas_por_usuario
```

E outra para o histórico:

```text
mensagens_por_conversa
```

Isso reduz flexibilidade, porque só podemos consultar bem os caminhos planejados. Em troca, ganhamos previsibilidade de performance. Essa é uma troca fundamental em bancos NoSQL distribuídos.

## 19. Cuidados de produção em um chat real

O projeto acadêmico é funcional, mas um chat real teria cuidados extras. O primeiro seria paginação. Uma conversa grande pode ter milhões de mensagens; portanto, a aplicação não deveria carregar tudo de uma vez. O ideal seria usar `LIMIT` e paginação pelo próprio driver.

O segundo cuidado seria tamanho da partição. Se uma única conversa for grande demais, todas as mensagens ficam na mesma partition key. Para grupos enormes, poderia ser melhor particionar por janela de tempo:

```text
PRIMARY KEY ((conversa_id, bucket_dia), mensagem_id)
```

Assim, cada dia ou mês de mensagens ficaria em uma partição diferente. Essa técnica evita partições gigantes.

O terceiro cuidado seria presença online. Status como "online", "digitando" e "visto por último" mudam com muita frequência. Embora seja possível gravar isso em Cassandra, muitas arquiteturas usam Redis para presença em tempo real, porque esses dados são voláteis.

O quarto cuidado seria busca textual. Cassandra não é uma ferramenta de busca. Para pesquisar mensagens por palavra, seria melhor enviar os dados também para Elasticsearch ou OpenSearch.

O quinto cuidado seria idempotência. Em sistemas de chat, uma mensagem pode ser reenviada se a conexão cair. Um sistema real precisaria de identificadores de cliente ou mecanismos para evitar duplicidade.

## 20. Relação com vantagens e desvantagens no contexto do chat

As vantagens aparecem com clareza. A escrita de mensagens é rápida, a leitura por conversa é natural e o cluster pode crescer horizontalmente. A arquitetura peer-to-peer ajuda na disponibilidade, e a modelagem por partition key torna o histórico de conversa eficiente.

As desvantagens também aparecem. Ao duplicar resumos em `conversas_por_usuario`, a aplicação passa a ser responsável por manter esses dados coerentes. Se uma atualização falha no meio do caminho, pode haver diferença temporária entre o histórico real e o resumo exibido. Esse é um exemplo prático de consistência eventual.

Outro ponto é o delete. Apagar mensagens cria tombstones. Se o sistema tiver muitas exclusões, a equipe precisa monitorar compaction, TTL e tamanho das partições. Em alguns produtos, apagar mensagem pode ser implementado como "marcar como removida" em vez de deletar imediatamente, dependendo da regra de negócio.

Por fim, confirmação de leitura é um exemplo de funcionalidade aparentemente simples, mas distribuída. No projeto, usamos um contador didático `lida_por_count` e atualizamos `ultima_leitura` do participante. Em produção, seria preciso garantir que a mesma leitura não seja contada duas vezes e talvez modelar leituras por usuário em uma tabela própria.

## 21. Conclusão

Apache Cassandra é uma escolha coerente para partes importantes de um chat em tempo real. Ele oferece escrita rápida, alta disponibilidade, distribuição horizontal e consultas eficientes por chave. A principal mudança em relação ao modelo relacional é a forma de pensar: em Cassandra, modelamos primeiro as consultas e aceitamos duplicação quando ela torna a leitura mais eficiente.

No projeto, `mensagens_por_conversa`, `conversas_por_usuario` e `participantes_por_conversa` mostram essa ideia na prática. Cada tabela existe porque responde uma pergunta específica da aplicação.

## 22. Referências bibliográficas

- Apache Cassandra Documentation — Architecture Overview: https://cassandra.apache.org/doc/stable/cassandra/architecture/overview.html
- Apache Cassandra Documentation — Storage Engine: https://cassandra.apache.org/doc/stable/cassandra/architecture/storage-engine.html
- Apache Cassandra Documentation — Dynamo concepts, consistent hashing, gossip and vnodes: https://cassandra.apache.org/doc/latest/cassandra/architecture/dynamo.html
- Apache Cassandra Documentation — Compaction overview: https://cassandra.apache.org/doc/stable/cassandra/managing/operating/compaction/overview.html
- DataStax Java Driver Documentation: https://docs.datastax.com/en/developer/java-driver/index.html
- Apache Cassandra Project: https://cassandra.apache.org/
- Lakshman, A.; Malik, P. Cassandra: A Decentralized Structured Storage System. Facebook, 2009.

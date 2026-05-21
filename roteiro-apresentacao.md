# Roteiro da Apresentação — Banco de Dados Orientado a Coluna: Apache Cassandra

## Slide 1: Capa (30 segundos)

"Boa apresentação, pessoal. Nosso trabalho é sobre bancos NoSQL orientados a coluna, usando o Apache Cassandra. Para a aplicação prática, escolhemos um sistema de chat em tempo real, parecido com WhatsApp, Discord ou Slack. A escolha faz sentido porque chat gera muitas mensagens, precisa de baixa latência e normalmente consulta as mensagens recentes de uma conversa. Esse padrão combina muito bem com Cassandra."

"Durante a apresentação, vamos explicar o paradigma orientado a coluna, as características do Cassandra, suas vantagens e limitações, e no final vamos mostrar uma aplicação CRUD funcionando com comandos CQL aparecendo em tempo real."

## Slide 2: O que é o Paradigma Orientado a Coluna? (2 minutos)

"Quando falamos de banco orientado a coluna em NoSQL, estamos falando de wide column store. Ele organiza dados em famílias de colunas, com linhas identificadas por chaves de partição. O ponto mais importante é que a modelagem não começa pelo relacionamento entre entidades, mas pelas perguntas que a aplicação precisa responder."

"Em um banco relacional, eu poderia criar tabelas para usuários, conversas, participantes e mensagens e depois juntar tudo com JOIN. No Cassandra, essa não é a abordagem ideal. Aqui eu penso primeiro: quais são as consultas mais importantes do chat? Uma delas é: 'quais são as mensagens mais recentes desta conversa?'. Então eu crio uma tabela `mensagens_por_conversa`, com `conversa_id` como partition key e `mensagem_id` como clustering key."

"A partition key decide onde os dados ficam no cluster. A clustering key organiza os dados dentro da partição. No nosso projeto, usamos `TIMEUUID` para as mensagens, porque ele permite ordenar mensagens pelo tempo de envio."

"Então Cassandra não é um banco relacional com colunas diferentes. Ele é um banco distribuído em que as tabelas são desenhadas para consultas específicas."

## Slide 3: Características do Paradigma (2 minutos)

"As principais características do paradigma wide column são escalabilidade horizontal, alta disponibilidade, escrita rápida e modelagem orientada a consultas."

"Escalabilidade horizontal significa que o banco cresce adicionando novos nós ao cluster. Em um chat, isso é importante porque, conforme aumentam usuários e mensagens, podemos distribuir a carga."

"Alta disponibilidade também é essencial. Um chat precisa continuar funcionando mesmo se parte da infraestrutura falhar. O Cassandra usa arquitetura peer-to-peer, então não existe um único servidor mestre que derruba tudo se falhar."

"Outra característica é a escrita massiva. Chats geram muitas mensagens pequenas. Cassandra é muito forte nesse tipo de carga, porque sua escrita passa por commit log, memtable e SSTable."

"E por último, a desnormalização. No nosso projeto, uma conversa aparece na tabela `conversas` e também em `conversas_por_usuario`. Isso parece duplicação, mas no Cassandra é proposital: duplicamos para ler rápido."

## Slide 4: Apache Cassandra — Visão Geral (2 minutos)

"O Apache Cassandra foi criado no Facebook em 2008, justamente para resolver problemas de escala. Depois foi doado para a Apache Foundation e virou um projeto open source."

"A arquitetura dele é peer-to-peer. Todos os nós têm papel parecido, e qualquer nó pode receber uma requisição do cliente. Esse nó atua como coordenador, encaminhando a operação para as réplicas corretas."

"A linguagem usada é CQL, Cassandra Query Language. Ela parece SQL na sintaxe, com comandos como `CREATE TABLE`, `INSERT`, `SELECT`, `UPDATE` e `DELETE`. Mas a forma de pensar é diferente: não temos JOINs e não fazemos consultas livres como em um banco relacional."

"Cassandra também trabalha com consistência ajustável. Em algumas operações, podemos priorizar disponibilidade e aceitar consistência eventual. Em outras, podemos exigir quórum. Isso é importante em sistemas distribuídos."

## Slide 5: Quem usa Cassandra no mundo real (1 minuto)

"Cassandra aparece em ambientes de grande escala. O Facebook foi a origem do projeto. Empresas como Netflix, Apple, Uber, Instagram, Spotify, Discord e eBay são frequentemente citadas em materiais técnicos e estudos de caso relacionados a Cassandra."

"O padrão dessas empresas é parecido: muito dado chegando, necessidade de disponibilidade alta e consultas previsíveis. Em chat, isso aparece claramente. A aplicação recebe mensagens o tempo todo e precisa buscar rapidamente as mensagens recentes de uma conversa."

## Slide 6: Vantagens (1.5 minutos)

"A primeira vantagem é escalabilidade linear horizontal. Se o número de mensagens cresce, adicionamos nós ao cluster."

"A segunda é alta disponibilidade. Como não existe master único, o sistema pode continuar atendendo mesmo se algum nó falhar."

"A terceira é a performance de escrita. Para chat, isso é fundamental, porque cada mensagem enviada é uma escrita."

"A quarta vantagem é o modelo de dados orientado à consulta. A tabela `mensagens_por_conversa` é desenhada exatamente para o histórico da conversa. Assim, buscar as mensagens recentes é simples e rápido."

"Também vale citar o CQL, que ajuda na curva de aprendizado porque lembra SQL, mesmo que as regras de modelagem sejam diferentes."

## Slide 7: Desvantagens (1.5 minutos)

"A principal desvantagem é que Cassandra não suporta JOINs. Se eu quiser consultar qualquer relacionamento arbitrário, preciso ter uma tabela preparada para isso."

"Outra desvantagem é que a modelagem precisa ser planejada antes. Em um chat, se eu quiser buscar mensagens por palavra-chave, por exemplo, Cassandra puro não é ideal. Para isso, seria melhor integrar com Elasticsearch ou OpenSearch."

"A consistência eventual também pode gerar situações temporárias diferentes entre usuários. Por exemplo, um indicador de mensagem lida pode não aparecer instantaneamente para todos dependendo da configuração."

"Deletes também exigem cuidado. Cassandra usa tombstones, que são marcadores de exclusão. Em chats, apagar muitas mensagens pode gerar muitos tombstones e afetar performance."

## Slide 8: Cassandra para Chat em Tempo Real — Por que faz sentido? (2 minutos)

"Chat em tempo real combina muito bem com Cassandra porque a principal consulta é previsível: listar mensagens recentes de uma conversa. Isso fica eficiente com a tabela `mensagens_por_conversa`, onde `conversa_id` é a partition key."

"Quando uma mensagem é enviada, o Cassandra grava na partição daquela conversa. Como usamos `TIMEUUID` e clustering order descendente, as mensagens mais recentes aparecem primeiro."

"Outra consulta importante é listar conversas de um usuário. Para isso, temos `conversas_por_usuario`. Essa tabela é desnormalizada e guarda um resumo da conversa para cada participante. Assim, a tela inicial do chat não precisa fazer JOIN entre usuário, conversa, participantes e mensagens."

"As desvantagens no contexto são claras: busca textual dentro das mensagens não é boa no Cassandra puro, editar ou apagar mensagens exige cuidado com tombstones, e contadores como mensagens não lidas precisam de modelagem própria."

"Mesmo assim, para histórico de mensagens, conversas por usuário e alta disponibilidade, Cassandra é uma escolha coerente."

## Slide 9: Demonstração Prática — CRUD (3 minutos)

"Agora vamos para a demo. Primeiro vou abrir a interface web. Do lado esquerdo temos as seções: usuários, conversas, participantes e mensagens. Do lado direito temos o console CQL em tempo real."

"Vou criar dois ou três usuários. Isso gera `INSERT` na tabela `usuarios`. Depois vou criar uma conversa, selecionando os participantes. Aqui gravamos na tabela `conversas`, em `participantes_por_conversa` e também em `conversas_por_usuario`, porque cada participante precisa enxergar essa conversa na própria lista."

"Agora vou enviar mensagens. Cada envio grava em `mensagens_por_conversa`, particionado por `conversa_id`, e atualiza o resumo da última mensagem nas conversas dos participantes."

"Depois vou listar as mensagens da conversa. Essa é a consulta principal do projeto: `SELECT ... FROM mensagens_por_conversa WHERE conversa_id = ?`. Reparem que não tem JOIN. A tabela já foi desenhada para essa leitura."

"Em seguida vou editar uma mensagem, marcar como lida, deletar uma mensagem e remover um participante. Durante tudo isso, o console CQL mostra o que está acontecendo no Cassandra."

## Slide 10: Conclusão e Perguntas (30 segundos)

"Para concluir, Cassandra é um banco NoSQL orientado a coluna, distribuído e muito forte para escrita e consultas por chave bem planejada. Em um chat em tempo real, ele faz sentido porque mensagens são eventos frequentes e o histórico por conversa é uma consulta muito previsível."

"O principal aprendizado é que a modelagem Cassandra nasce das consultas. No nosso projeto, criamos tabelas para mensagens por conversa, participantes por conversa e conversas por usuário. Isso evita JOINs e torna a leitura rápida."

"Obrigado pela atenção. Agora ficamos disponíveis para perguntas."

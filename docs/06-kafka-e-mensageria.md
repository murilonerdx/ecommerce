# 06 — Kafka e Mensageria

> Código de referência: `infra/docker-compose.yml` (broker) e todos os `*/messaging/`

## 1. Kafka é um LOG, não uma fila

A abstração central do Kafka é o **log append-only particionado**. Mensagens são
acrescentadas ao fim; consumidores leem avançando um **offset**. Diferente de uma
fila tradicional, **ler não apaga**: vários consumidores leem o mesmo log em ritmos
diferentes, e mensagens ficam retidas por tempo/tamanho configurável.

```
 Tópico "orders.events", partição 0:
   offset:   0      1      2      3      4   ← fim (high-water mark)
           [Placed][Placed][Conf.][Placed][Canc.]
                    ▲                       ▲
            grupo "order-saga"      grupo "orders-projection"
            (offset 1)              (offset 4)   ← cada grupo tem seu próprio offset
```

## 2. Tópicos, partições e ordem

- Um **tópico** é dividido em **partições**. A partição é a unidade de paralelismo e
  de ordem: **a ordem só é garantida DENTRO de uma partição**, nunca entre elas.
- O produtor escolhe a partição por `hash(key) % numPartições`. Por isso usamos
  `orderId` como **key** em todo lugar (ver
  [`MessagePublisher`](../building-blocks/src/main/java/com/study/ecommerce/buildingblocks/messaging/MessagePublisher.java)):
  todas as mensagens de um pedido caem na MESMA partição e são processadas **em
  ordem**. Sem isso, `OrderConfirmed` poderia ser processado antes de `OrderPlaced`.

## 3. Consumer groups e rebalance

Um **consumer group** divide as partições entre suas instâncias: cada partição é
lida por exatamente uma instância do grupo. Escalar o consumidor = adicionar
instâncias (até o nº de partições). Quando instâncias entram/saem, há um
**rebalance** (redistribuição das partições) — momento em que mensagens podem ser
reentregues (daí a idempotência).

Grupos diferentes recebem **todas** as mensagens independentemente. No nosso
sistema, `orders.events` é lido por dois grupos: `orders-projection` (atualiza o
read model) e `order-saga` (inicia a saga). Ambos veem o `OrderPlaced`.

## 4. Garantias de entrega

| Garantia | Significado | Nós usamos |
|---|---|---|
| at-most-once | pode perder, nunca duplica | ❌ |
| **at-least-once** | nunca perde, pode duplicar | ✅ (padrão) |
| exactly-once | nem perde nem duplica | possível (transações Kafka), mas caro |

Como vivemos em **at-least-once**, **todo consumidor é idempotente**. É a regra de
ouro de sistemas event-driven.

## 5. O "dual write problem" e a Transactional Outbox

Não dá para gravar no Postgres **e** publicar no Kafka atomicamente (são dois
sistemas; um pode falhar após o outro). Solução: a
[**Outbox**](../services/orders/src/main/java/com/study/ecommerce/orders/infrastructure/persistence/JdbcOutboxAdapter.java).
Gravamos o evento e a linha de outbox na MESMA transação Postgres; o
[`OutboxRelay`](../services/orders/src/main/java/com/study/ecommerce/orders/infrastructure/messaging/OutboxRelay.java)
lê a outbox e publica no Kafka depois. Se o relay cair, ele retoma — at-least-once,
sem nunca perder um evento. (Alternativa de produção: **CDC** com Debezium lendo o
WAL do Postgres.)

## 6. Serialização e o cabeçalho de tipo

Usamos `JsonSerializer`/`JsonDeserializer` do Spring Kafka. O produtor injeta um
header `__TypeId__` com a classe; o consumidor o usa para reconstruir o record certo
— é o que permite o roteamento por `@KafkaHandler` (um tópico, vários tipos).

⚠️ **Segurança:** configuramos `spring.json.trusted.packages: "*"` (confia em
qualquer pacote) por simplicidade. Em produção, **restrinja** a
`com.study.ecommerce.contracts` para não desserializar classes arbitrárias vindas
de um produtor malicioso.

⚠️ **Acoplamento:** compartilhar o jar `contracts` é simples mas amarra os serviços
ao mesmo build. Em escala, use um **Schema Registry** (Avro/Protobuf) com regras de
compatibilidade evolutiva (backward/forward), versionando o esquema fora do código.

## 7. KRaft (sem Zookeeper)

Rodamos o Kafka em modo **KRaft**: os metadados do cluster (quem é líder de cada
partição, configs, etc.) viram um **log replicado por Raft** entre os *controllers*.
Isso elimina o Zookeeper. O detalhe do consenso está em [08 — Raft](08-raft-e-consenso.md).

## 8. Exercícios

1. Liste os tópicos: `docker exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list`.
2. Consuma um tópico ao vivo:
   `docker exec kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic orders.events --from-beginning`.
3. Recrie `orders.events` com 3 partições e crie vários pedidos. Como a ordem por
   `orderId` continua garantida mesmo com 3 partições?
4. Pare a projeção, crie pedidos, religue. Os eventos retidos no log são processados?

➡️ Próximo: [07 — CAP e Consistência](07-cap-e-consistencia.md)

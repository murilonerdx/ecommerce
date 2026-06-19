# Serviço `orders` — referência de CQRS + Event Sourcing + Hexagonal

Este é o serviço para **estudar a fundo**. Ele materializa, juntos, quatro padrões.

## Mapa hexagonal (onde cada coisa mora)

```
infrastructure/web        ─┐                          ┌─ infrastructure/persistence
  OrderController          │   PORTS DE ENTRADA        │    PostgresEventStore  (EventStore)
  (REST, driving adapter)  ├─► PlaceOrderUseCase  ◄────┤    OrderRepositoryAdapter
infrastructure/messaging   │   ConfirmOrderUseCase     │    JdbcOutboxAdapter   (OutboxPort)
  OrderCommandListener     │   CancelOrderUseCase      │    RedisOrderReadModel (OrderReadModel)
  (Kafka, driving adapter) │   OrderQueries            │   infrastructure/messaging
                           │                           │    OutboxRelay (publica no Kafka)
                           ▼                           ▼
                    application/service          PORTS DE SAÍDA
                    (casos de uso, finos)        (OrderRepository, OutboxPort,
                           │                      OrderReadModel, EventStore)
                           ▼
                    domain/model  ── Order (agregado), OrderItem, OrderId, OrderStatus
                    domain/event  ── OrderPlaced/Confirmed/Cancelled (eventos de domínio)
```

Regra de ouro: **as setas de dependência apontam para dentro**. O `domain` não
importa nada de Spring/Kafka/JDBC. A `infrastructure` depende da `application`, que
depende do `domain` — nunca o contrário.

## O ciclo de vida de um pedido (write side)

1. `POST /orders` → `OrderController` → `PlaceOrderUseCase`.
2. `Order.place(...)` valida invariantes e **gera** `OrderPlacedEvent` (não muta campos direto).
3. `OrderRepositoryAdapter.save` → `PostgresEventStore.appendToStream` (INSERT append-only, versão = 1).
4. Na **mesma transação**, `JdbcOutboxAdapter` grava o evento de integração na outbox.
5. `OutboxRelay` (assíncrono) publica `OrderPlaced` no tópico `orders.events`.
6. `OrderProjectionListener` consome e popula o **read model** no Redis (eventual).
7. `GET /orders/{id}` lê do Redis; `GET /orders/{id}/history` relê os eventos do Postgres.

## 🔬 Pontos de quebra (experimente e observe)

| Experimento | Como | O que observar |
|---|---|---|
| **Eventual consistency** | `POST /orders` e imediatamente `GET /orders/{id}` | Pode dar 404 por alguns ms até a projeção chegar. |
| **Event sourcing é a verdade** | `GET /orders/{id}/history` | Você vê o stream cru de eventos, em ordem, com versões. |
| **Reconstrução de estado** | Apague a chave no Redis (`redis-cli DEL order:<id>`) | O `/history` continua intacto (fonte da verdade no Postgres). |
| **Outbox at-least-once** | Derrube o Kafka, crie um pedido, religue o Kafka | O pedido fica na outbox e é publicado quando o Kafka volta. |
| **Concorrência otimista** | Confirme e cancele o mesmo pedido em corrida | Um vence; o outro recebe 409 (conflito de versão na PK). |
| **Invariante de domínio** | Tente cancelar um pedido já `CONFIRMED` | HTTP 422 (DomainException), não 500. |

## Perguntas de revisão

1. Por que `apply(event)` não pode ter efeitos colaterais (I/O, validação)?
2. Se a projeção do Redis tiver um bug, como você corrige os dados históricos?
3. Por que o outbox precisa estar na **mesma transação** do append de eventos?
4. O que acontece se dois `ConfirmOrder` chegarem para o mesmo pedido? Por que é seguro?

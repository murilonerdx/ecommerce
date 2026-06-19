# 04 — Event Sourcing

> Código de referência: `building-blocks/eventsourcing/` e `services/orders/infrastructure/persistence/`

## 1. A inversão fundamental

CRUD tradicional guarda o **estado atual** e perde a história ("o saldo é 100").
Event Sourcing guarda os **eventos** e deriva o estado ("+50, +70, -20 → 100"). O
estado vira uma **função** do histórico:

```
estadoAtual = fold(apply, estadoVazio, [evento1, evento2, ..., eventoN])
```

No código, esse `fold` é o [`AggregateRoot.replay`](../building-blocks/src/main/java/com/study/ecommerce/buildingblocks/ddd/AggregateRoot.java):

```java
public final void replay(List<? extends DomainEvent> history) {
    for (DomainEvent event : history) { apply(event); version++; }
}
```

## 2. O event store

É uma tabela **append-only** (`orders.event_store`). Nunca UPDATE, nunca DELETE.
Veja o schema em [`init.sql`](../infra/postgres/init.sql) e a implementação em
[`PostgresEventStore`](../services/orders/src/main/java/com/study/ecommerce/orders/infrastructure/persistence/PostgresEventStore.java).

A chave primária faz dois trabalhos:

```sql
PRIMARY KEY (aggregate_id, sequence_no)
```

1. **Ordena** o stream de cada agregado (sequence_no = 1, 2, 3...).
2. **Garante concorrência otimista**: dois escritores tentando gravar a versão 4 do
   mesmo pedido colidem na PK; um vence, o outro recebe
   `ConcurrencyConflictException`. Sem locks, sem perder escrita.

## 3. O ciclo de vida: load → behavior → save

[`EventSourcedRepository`](../building-blocks/src/main/java/com/study/ecommerce/buildingblocks/eventsourcing/EventSourcedRepository.java):

```java
// load: lê o stream e reconstrói o agregado por replay
public Optional<A> load(ID id) {
    List<StoredEvent> stream = eventStore.readStream(id.toString());
    A aggregate = createEmpty();
    aggregate.replay(stream.stream().map(serializer::deserialize).toList());
    return Optional.of(aggregate);
}

// save: anexa só os eventos NOVOS, com a versão lida como expectedVersion
public void save(A aggregate) {
    long expectedVersion = aggregate.version();
    // ...calcula sequence_no e chama eventStore.appendToStream(...)
}
```

## 4. Por que `apply` não pode ter efeitos colaterais

`apply` roda em DOIS momentos: ao processar um comando novo E ao reconstruir do
histórico (replay). Se `apply` fizesse I/O (ex.: cobrar um cartão), o replay
**recobraria** o cartão toda vez que você carregasse o pedido. Por isso a regra:
`apply` só muta campos. Efeitos colaterais ficam fora (no handler / via eventos de
integração).

## 5. Superpoderes que você ganha

- **Auditoria grátis e completa.** `GET /orders/{id}/history` mostra exatamente o
  que aconteceu, em ordem. Veja [`OrderEventView`](../services/orders/src/main/java/com/study/ecommerce/orders/application/query/OrderEventView.java).
- **Time travel / debugging.** Você pode reconstruir o estado do pedido em qualquer
  ponto, parando o replay numa versão.
- **Novas projeções retroativas.** Inventou uma tela nova? Reprojete relendo todos os
  eventos que já existem — dados históricos inclusos.
- **A verdade é durável.** Se a projeção (Redis) corromper, apague e reconstrua. O
  event store nunca mente.

## 6. Os custos (seja honesto)

- **Versionamento de eventos (upcasting).** Eventos vivem para sempre; o formato
  precisa evoluir com cuidado. Nosso `eventType` usa o nome da classe — em produção,
  prefira nomes lógicos versionados (`order.placed.v1`).
- **Consultas ad-hoc são ruins** sobre o event store puro — daí o CQRS (projeções).
- **Snapshots.** Agregados com milhares de eventos ficam caros de reconstruir. A
  solução é o **snapshot**: guarde o estado na versão N e replay só do N+1 em diante.
  (Não implementado aqui — é o exercício 2.)
- **Curva de aprendizado e tooling.** É mais difícil que CRUD. Use onde o histórico
  é valioso (pedidos, contas, auditoria), não em tudo.

## 7. Serialização

[`OrderEventSerializer`](../services/orders/src/main/java/com/study/ecommerce/orders/infrastructure/persistence/OrderEventSerializer.java)
traduz `DomainEvent` ⇄ JSON e mantém um registro `eventType → classe`. O domínio não
conhece Jackson — a serialização é um detalhe de infraestrutura (port `EventSerializer`).

## 8. Exercícios

1. Crie um pedido, confirme-o e chame `/history`. Quantos eventos? Quais versões?
2. Implemente **snapshots**: a cada 50 eventos, grave um snapshot; ajuste o `load`
   para começar do snapshot mais recente. Meça a diferença no tempo de `load`.
3. Adicione um evento `OrderItemAdded` e o método `addItem`. O que muda no `apply`?
4. Por que apagar a chave do Redis (`DEL order:<id>`) não afeta o `/history`?

➡️ Próximo: [05 — Sagas](05-sagas.md)

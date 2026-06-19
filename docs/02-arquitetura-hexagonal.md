# 02 — Arquitetura Hexagonal (Ports & Adapters)

> Código de referência: `services/orders/` (estrutura `domain` / `application` / `infrastructure`)

## 1. A ideia em uma frase

> O domínio fica no **centro** e não conhece o mundo externo. Tudo que é tecnologia
> (HTTP, Kafka, JDBC, Redis) fica na **borda**, conectado por **ports** (interfaces)
> e **adapters** (implementações).

Também chamada de "Ports & Adapters" (Alistair Cockburn) ou "Onion/Clean
Architecture". A regra única: **as dependências apontam para dentro**.

```
         (mundo externo)                         (mundo externo)
   ┌───────────────────────┐               ┌───────────────────────┐
   │  DRIVING ADAPTERS      │               │   DRIVEN ADAPTERS      │
   │  (quem CHAMA a gente)  │               │  (quem A GENTE chama)  │
   │  OrderController (REST)│               │  PostgresEventStore    │
   │  OrderCommandListener  │               │  RedisOrderReadModel   │
   │  (Kafka)               │               │  JdbcOutboxAdapter     │
   └──────────┬────────────┘               └───────────▲───────────┘
              │ usa                                     │ implementa
        ┌─────▼──────────── PORTS DE ENTRADA ───────────┴─────┐
        │   PlaceOrderUseCase, OrderQueries  │  PORTS DE SAÍDA │
        │                                    │  OrderRepository│
        │            application/            │  OutboxPort     │
        │         (casos de uso finos)       │  OrderReadModel │
        └──────────────────┬─────────────────────────────────┘
                           │ usa
                    ┌──────▼──────┐
                    │   domain    │  ← Order, OrderItem, eventos
                    │ (Java puro) │     ZERO imports de framework
                    └─────────────┘
```

## 2. O mapa no nosso código

| Camada | Pacote | Pode importar | NÃO pode importar |
|---|---|---|---|
| **domain** | `orders.domain` | só `building-blocks` e JDK | Spring, Kafka, JDBC |
| **application** | `orders.application` | domain + ports | adapters concretos |
| **infrastructure** | `orders.infrastructure` | tudo | (é a borda) |

Verifique você mesmo: abra qualquer classe em `domain/` — não há `import org.springframework`.
Isso é a arquitetura sendo **testável e durável**: o coração do sistema não depende
de nenhuma moda de framework.

## 3. Ports de entrada (driving) vs. de saída (driven)

- **Port de entrada**: como o mundo aciona a aplicação. Ex.:
  [`PlaceOrderUseCase`](../services/orders/src/main/java/com/study/ecommerce/orders/application/port/in/PlaceOrderUseCase.java).
  Múltiplos adapters podem chamá-lo: o `OrderController` (REST) e o
  `OrderCommandListener` (Kafka) acionam casos de uso **sem o domínio saber qual**.

- **Port de saída**: o que a aplicação precisa do mundo. Ex.:
  [`OrderRepository`](../services/orders/src/main/java/com/study/ecommerce/orders/application/port/out/OrderRepository.java)
  fala "carregue/salve um Order" — não menciona SQL. O adapter
  [`OrderRepositoryAdapter`](../services/orders/src/main/java/com/study/ecommerce/orders/infrastructure/persistence/OrderRepositoryAdapter.java)
  traduz para event sourcing no Postgres.

## 4. O ganho concreto

Quer trocar **REST por gRPC**? Escreva outro driving adapter; a aplicação não muda.
Quer trocar o **event store do Postgres por EventStoreDB**? Escreva outro driven
adapter de `EventStore`; o domínio não muda. Quer **testar o caso de uso sem
infraestrutura**? Implemente os ports de saída com fakes em memória — sem subir
Postgres/Kafka.

## 5. Dependency Inversion na prática

Note que `EventStore` é uma interface no `building-blocks` (centro), e
`PostgresEventStore` (borda) a implementa. A seta de dependência aponta da borda
para o centro — **invertida** em relação ao fluxo de chamada. É o "D" do SOLID
sustentando o hexágono. O Spring faz o "wiring" injetando o adapter onde o port é
esperado.

## 6. Exercícios

1. Implemente um `InMemoryOrderRepository` (fake) e escreva um teste de
   `PlaceOrderService` sem Spring/Postgres. O que isso prova sobre o acoplamento?
2. Adicione um adapter de entrada via CLI (`CommandLineRunner`) que cria um pedido.
   Quantas linhas no domínio você precisou mudar? (Resposta esperada: zero.)
3. Por que `OrderController` não pode injetar `PostgresEventStore` diretamente?

➡️ Próximo: [03 — CQRS](03-cqrs.md)

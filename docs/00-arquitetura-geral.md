# 00 — Arquitetura geral

> Leia este documento primeiro. Ele dá o mapa; os demais aprofundam cada região.

## 1. O problema que estamos modelando

Um **checkout de e-commerce** é o exemplo canônico de transação distribuída porque
exige coordenar três capacidades que, no mundo real, são sistemas separados, com
bancos separados, times separados e que falham de forma independente:

- **Estoque** (inventory): há unidades suficientes?
- **Pagamento** (payments): o cartão foi aprovado?
- **Envio** (shipping): conseguimos despachar?

Não existe um "BEGIN TRANSACTION" que abranja os três. Precisamos de outra coisa:
uma **saga** (docs/05).

## 2. Bounded Contexts (DDD estratégico)

Dividimos o sistema em **contextos delimitados**, cada um dono do seu modelo e dos
seus dados:

| Contexto | Responsabilidade | Estado |
|---|---|---|
| `orders` | Ciclo de vida do pedido | Event store (Postgres) + read model (Redis) |
| `order-saga` | Coordenar o checkout | Máquina de estados (Postgres) |
| `payments` | Aprovar/recusar cobrança | Idempotência (Redis) |
| `inventory` | Reservar/liberar estoque | Contadores (Redis) |
| `shipping` | Agendar envio | Idempotência (Redis) |

Regra de ouro: **nenhum serviço acessa o banco de outro**. Eles se comunicam só por
mensagens no Kafka, usando contratos explícitos (módulo `contracts`).

## 3. As quatro arquiteturas, sobrepostas

Este projeto não ensina um padrão de cada vez — ensina como eles **coexistem**:

```
┌─ Arquitetura Hexagonal (docs/02) ──── organiza CADA serviço por dentro
│    domain ← application ← infrastructure (dependências apontam pra dentro)
│
├─ CQRS (docs/03) ───────────────────── separa escrita de leitura no orders
│    write: command → event store      read: query → projeção (Redis)
│
├─ Event Sourcing (docs/04) ─────────── o estado do orders É a lista de eventos
│    Order = fold(apply, eventos)
│
└─ Sagas (docs/05) ──────────────────── coordenam a transação distribuída
     orquestração + compensação (rollback semântico)
```

## 4. Como os dados fluem (o "happy path")

```
POST /orders
   │  (HTTP, adapter de entrada)
   ▼
orders: PlaceOrderService  ──grava──►  event_store (OrderPlaced, v1)
   │                         (mesma TX)  outbox
   ▼  OutboxRelay (polling)
Kafka: orders.events ──────────────────────────────┐
   │                                                 │
   ├─► orders projection ──► Redis (read model)      │ (eventual consistency)
   │                                                 │
   ▼                                                 ▼
order-saga consome OrderPlaced                 GET /orders/{id} lê do Redis
   │  ReserveStock →   inventory  → StockReserved
   │  ProcessPayment → payments   → PaymentApproved
   │  ScheduleShipping → shipping → ShippingScheduled
   │  ConfirmOrder →   orders     → OrderConfirmed (v2)
   ▼
saga COMPLETED
```

## 5. Infraestrutura e o que cada peça ensina

| Peça | Papel | Conceito de sistemas distribuídos |
|---|---|---|
| **Kafka (KRaft)** | Log de eventos/comandos | Consenso **Raft** (docs/08), **partições** e **replicação** (docs/09) |
| **PostgreSQL** | Event store + saga | Durabilidade, concorrência otimista, replicação (docs/09) |
| **Redis** | Read model, locks, idempotência | Disponibilidade (AP) no **CAP** (docs/07) |
| **OpenTelemetry + Jaeger** | Tracing distribuído | Observabilidade de fluxos assíncronos (docs/10) |
| **Kubernetes** | Orquestração | Réplicas, probes, scaling (docs/11) |

## 6. Roadmap / status

- ✅ `building-blocks`, `contracts`
- ✅ `orders` (CQRS + ES + Hexagonal completos)
- ✅ `order-saga` (orquestração + compensação)
- ✅ `payments`, `inventory`, `shipping` (participantes enxutos)
- ✅ `infra` (docker-compose) e `k8s` (manifests)
- 🧪 Exercícios sugeridos no fim de cada doc e no README de cada serviço

## 7. Próximo passo

Siga para [01 — DDD](01-ddd.md) e abra `services/orders/domain` em paralelo.

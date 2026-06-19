# DDD Event-Driven E-commerce — Laboratório de Estudos Avançados

> Um monorepo **didático e executável** para dominar, na prática, os pilares de
> sistemas distribuídos modernos: **DDD**, **Arquitetura Hexagonal**, **CQRS**,
> **Event Sourcing**, **Sagas**, com **Kafka (KRaft/Raft)**, **PostgreSQL**,
> **Redis**, **Kubernetes** e **OpenTelemetry**.
>
> Cada decisão arquitetural é explicada em `docs/`, ligando o *código que você lê*
> à *teoria que o sustenta* (CAP, consenso, replicação, particionamento).

---

## 1. Por que este projeto existe

A maioria dos tutoriais ensina *um* conceito isolado. Sistemas reais falham na
**interação** entre conceitos: o que acontece com a consistência (CAP) quando um
*saga* compensa uma transação enquanto uma partição do Kafka está sendo
reeleita (Raft)? Como um *read model* (CQRS) fica eventualmente consistente com o
*event store* (Event Sourcing)? Este laboratório existe para você **ver, rodar e
quebrar** essas interações.

O domínio escolhido — **checkout de e-commerce** — é o exemplo canônico de saga:
um pedido precisa coordenar **estoque**, **pagamento** e **envio**, três serviços
que não compartilham banco e podem falhar independentemente.

---

## 2. Mapa do sistema (visão de 10.000 pés)

```
                          ┌──────────────────────────────────────────────┐
   HTTP (REST)            │                  KAFKA (KRaft)                │
  ──────────────►  ┌──────┤   tópicos de eventos e comandos (Raft log)   ├──────┐
                   │      └──────────────────────────────────────────────┘      │
                   │            ▲          ▲          ▲          ▲               │
            ┌──────▼─────┐      │          │          │          │        ┌──────▼──────┐
            │   ORDERS   │      │          │          │          │        │ ORDER-SAGA  │
            │ (CQRS+ES)  │──────┘          │          │          │        │(orquestrador│
            │ hexagonal  │   orders.events │          │          │        │  + compens.)│
            └──────┬─────┘                 │          │          │        └──────┬──────┘
                   │                  ┌────┴────┐ ┌───┴────┐ ┌───┴─────┐         │
   write side ─────┤                  │PAYMENTS │ │INVENTORY│ │ SHIPPING│◄────────┘
   (event store)   │                  └─────────┘ └─────────┘ └─────────┘  comandos
                   │
            ┌──────▼─────┐        ┌─────────┐        ┌───────────────────────────┐
            │ PostgreSQL │        │  Redis  │        │  OpenTelemetry Collector  │
            │ event store│        │ read    │        │   → Jaeger (traces)       │
            │ + projeções│        │ model / │        └───────────────────────────┘
            └────────────┘        │ locks   │
                                  └─────────┘
```

**Fluxo do checkout (saga orquestrada):**

```
1. POST /orders                → Order(PENDING)  → publica OrderPlaced
2. ORDER-SAGA recebe OrderPlaced
3.   → comando ReserveStock    → INVENTORY → StockReserved | StockRejected
4.   → comando ProcessPayment  → PAYMENTS  → PaymentApproved | PaymentDeclined
5.   → comando ScheduleShipping→ SHIPPING  → ShippingScheduled
6.   → comando ConfirmOrder    → ORDERS    → Order(CONFIRMED)

Compensação (rollback semântico, NÃO rollback de transação):
   PaymentDeclined → ReleaseStock + CancelOrder
   StockRejected   → CancelOrder
```

---

## 3. Estrutura do monorepo

```
.
├── pom.xml                     # POM pai (Maven multi-módulo / reactor)
├── Dockerfile                  # build multi-stage parametrizado por MODULE
├── building-blocks/            # Kernel compartilhado: DDD, CQRS, Event Sourcing
├── contracts/                  # Eventos e comandos de integração (contratos Kafka)
├── services/
│   ├── orders/                 # ⭐ Serviço de referência: CQRS + ES + Hexagonal
│   ├── order-saga/             # Orquestrador da saga + lógica de compensação
│   ├── payments/               # Participante da saga (aprova/recusa pagamento)
│   ├── inventory/              # Participante da saga (reserva/libera estoque)
│   └── shipping/               # Participante da saga (agenda envio)
├── infra/
│   ├── docker-compose.yml      # Kafka(KRaft), Postgres, Redis, OTel, Jaeger
│   ├── postgres/init.sql       # Schema do event store e read models
│   └── otel/                   # Config do OpenTelemetry Collector
├── k8s/                        # Manifests Kubernetes (namespace, deployments...)
└── docs/                       # 📚 Um documento por conceito (leia em ordem)
```

---

## 4. Trilha de aprendizado (leia os `docs/` nesta ordem)

| # | Documento | Conceito | Onde ver no código |
|---|-----------|----------|--------------------|
| 00 | [Arquitetura geral](docs/00-arquitetura-geral.md) | Visão macro, bounded contexts | todo o repo |
| 01 | [DDD](docs/01-ddd.md) | Agregados, VOs, invariantes, eventos | `services/orders/domain` |
| 02 | [Arquitetura Hexagonal](docs/02-arquitetura-hexagonal.md) | Ports & Adapters | `orders/application/port` |
| 03 | [CQRS](docs/03-cqrs.md) | Separação command/query | `orders/application` |
| 04 | [Event Sourcing](docs/04-event-sourcing.md) | Estado = fold(eventos) | `building-blocks/eventsourcing` |
| 05 | [Sagas](docs/05-sagas.md) | Transações distribuídas + compensação | `services/order-saga` |
| 06 | [Kafka & Mensageria](docs/06-kafka-e-mensageria.md) | Log, partições, consumer groups | `*/infrastructure/messaging` |
| 07 | [CAP & Consistência](docs/07-cap-e-consistencia.md) | Trade-offs C/A/P | event store vs read model |
| 08 | [Raft & Consenso](docs/08-raft-e-consenso.md) | KRaft, eleição de líder | Kafka KRaft no compose |
| 09 | [Replicação & Particionamento](docs/09-replicacao-e-particionamento.md) | Sharding, ISR, RF | tópicos Kafka, Postgres |
| 10 | [Observabilidade / OpenTelemetry](docs/10-observabilidade-opentelemetry.md) | Traces distribuídos | OTel agent + collector |
| 11 | [Kubernetes](docs/11-kubernetes.md) | Deploy, scaling, probes | `k8s/` |

---

## 5. Como rodar

> Pré-requisitos: **Docker** + **Docker Compose v2**. Não é preciso instalar Java
> nem Maven — o build acontece dentro de uma imagem Maven (multi-stage).

```bash
# 1. Sobe a infraestrutura (espera ficar saudável)
docker compose -f infra/docker-compose.yml up -d --wait postgres redis kafka

# 2. Sobe os serviços + o frontend (faz o build no primeiro 'up')
docker compose -f infra/docker-compose.yml up -d --build

# 3. Acompanha os logs do fluxo da saga
docker compose -f infra/docker-compose.yml logs -f order-saga orders
```

> 🖥️ **Frontend (UI):** abra <http://localhost:8080> — uma SPA leve (nginx) onde você
> cria pedidos e **vê a saga avançar ao vivo** (timeline de estados), com o read
> model, o histórico de eventos e o estoque. Os botões de preset disparam o caminho
> feliz, a recusa de pagamento (compensação) e a falta de estoque.
>
> ⚠️ Em máquinas modestas, suba em ondas para não saturar o Docker (infra → apps →
> frontend). O agente OTel vem **desligado por padrão** (boot mais rápido); para
> ligar o tracing no Jaeger, exporte `APP_JAVA_TOOL_OPTIONS="-javaagent:/app/otel-agent.jar -Xmx320m"`.

Exercite o checkout:

```bash
# Cria um pedido (write side → event store → OrderPlaced no Kafka → saga começa)
curl -X POST http://localhost:8081/orders \
  -H 'Content-Type: application/json' \
  -d '{
        "customerId": "cust-42",
        "items": [
          {"sku": "SKU-CAFE", "quantity": 2, "unitPriceCents": 2500},
          {"sku": "SKU-CANECA", "quantity": 1, "unitPriceCents": 4000}
        ]
      }'

# Consulta o read model (query side, servido do Redis/projeção)
curl http://localhost:8081/orders/{orderId}

# Reconstrói o pedido a partir do zero (replay dos eventos do event store)
curl http://localhost:8081/orders/{orderId}/history
```

Observabilidade: abra **Jaeger** em <http://localhost:16686> e siga um trace do
`POST /orders` atravessando Orders → Kafka → Saga → Inventory → Payments.

> ⚡ **Atalho:** o script [`scripts/demo.ps1`](scripts/demo.ps1) (Windows PowerShell)
> executa o caminho feliz E o de compensação, mostrando o read model, o histórico de
> eventos e o estoque sendo devolvido. Rode `./scripts/demo.ps1` com a stack no ar.

---

## 6. Como **estudar** (não só rodar)

Cada serviço tem um `README.md` próprio com:
- **O conceito** que ele materializa.
- **Os pontos de quebra** ("experimente X e observe Y") — ex.: derrube um broker
  Kafka e veja a reeleição (Raft); recuse um pagamento e veja a compensação.
- **Perguntas de revisão** para fixar o aprendizado.

> 💡 Filosofia: leia o `docs/NN` → abra o código referenciado → rode → quebre →
> entenda por que quebrou. Repita.

---

## 7. Status de implementação

Este é um repositório de **estudo**, construído em fases (veja
[docs/00](docs/00-arquitetura-geral.md) → "Roadmap"). O serviço `orders` é a
referência completa de CQRS+ES+Hexagonal; os participantes da saga são enxutos de
propósito, para você focar na **coordenação distribuída**, não em CRUD.

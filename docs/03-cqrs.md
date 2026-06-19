# 03 — CQRS (Command Query Responsibility Segregation)

> Código de referência: `services/orders/application/` e `infrastructure/messaging/OrderProjectionListener.java`

## 1. A ideia

CQRS separa o **modelo de escrita** (commands) do **modelo de leitura** (queries).
Eles deixam de ser o mesmo objeto: cada lado é otimizado para o que faz.

```
                ┌────────────── WRITE SIDE ──────────────┐
 POST /orders → │ Command → Order (agregado) → event store│
                └─────────────────┬───────────────────────┘
                                  │ eventos
                                  ▼  (Kafka)
                           ┌─── PROJEÇÃO ───┐
                           │ atualiza o     │
                           │ read model     │
                           └──────┬─────────┘
                ┌──────────────── READ SIDE ──────────────┐
 GET /orders →  │ Query → read model (Redis, desnormalizado)│
                └──────────────────────────────────────────┘
```

## 2. Por que separar?

- **Otimizações opostas.** Escrita quer normalização e invariantes; leitura quer
  dados desnormalizados, prontos para a tela, rápidos. Forçar um modelo só serve
  mal aos dois.
- **Escala independente.** Sistemas reais leem muito mais do que escrevem. Você
  pode ter 1 nó de escrita e 20 réplicas de leitura.
- **Modelos diferentes para telas diferentes.** Você pode ter várias projeções da
  mesma escrita (uma para o cliente, uma para o BI, uma para busca).

## 3. No nosso código

**Write side** — [`PlaceOrderService`](../services/orders/src/main/java/com/study/ecommerce/orders/application/service/PlaceOrderService.java):
recebe `PlaceOrderCommand`, constrói o agregado, grava eventos. Retorna só o id.

**Read side** — [`OrderQueryService`](../services/orders/src/main/java/com/study/ecommerce/orders/application/service/OrderQueryService.java):
- `findById` lê o **read model** no Redis ([`OrderView`](../services/orders/src/main/java/com/study/ecommerce/orders/application/query/OrderView.java) — total já calculado).
- `history` lê o **event store** direto (auditoria).

**A ponte** — [`OrderProjectionListener`](../services/orders/src/main/java/com/study/ecommerce/orders/infrastructure/messaging/OrderProjectionListener.java):
consome `orders.events` e atualiza o Redis. É um consumidor Kafka comum.

## 4. Consistência EVENTUAL (o ponto que mais confunde)

Entre `POST /orders` (escrita) e o read model refletir o pedido, há uma **janela**:

```
escrita commitada → outbox → relay → Kafka → projeção → Redis
        (ms)                                              (visível)
```

Logo, um `GET` imediatamente após o `POST` **pode** retornar 404 por alguns
milissegundos. Isso não é bug — é a natureza de CQRS com projeção assíncrona. Você
trocou "read-your-writes imediato" por **escala e desacoplamento**.

> 🔬 **Experimente:** crie um pedido e faça o GET num loop apertado. Meça quantos ms
> até aparecer. Depois pare a projeção (escale o consumidor pra 0) e veja a escrita
> seguir funcionando enquanto a leitura "congela" no passado.

Se você PRECISA de read-your-writes, opções: ler do write side para aquele caso,
projeção síncrona, ou "versão esperada" no GET (o cliente sabe que espera v2).

## 5. CQRS ≠ Event Sourcing

São ortogonais. Dá para ter CQRS sem ES (duas tabelas, uma de escrita normalizada e
uma de leitura desnormalizada, sincronizadas por triggers/CDC). E dá para ter ES sem
CQRS. Aqui **combinamos os dois** porque se reforçam: o event store é uma fonte
perfeita para gerar quantas projeções você quiser.

## 6. Idempotência da projeção

Como o Kafka entrega "ao menos uma vez", a projeção pode ver o mesmo evento duas
vezes. Reaplicar `OrderPlaced` apenas sobrescreve a mesma `OrderView` — inofensivo.
Para projeções não idempotentes por natureza, guarde o `version`/`sequenceNo` do
último evento aplicado e ignore os já vistos (o campo `version` em `OrderView`
existe para isso).

## 7. Exercícios

1. Crie uma segunda projeção: `customer_orders` (lista de pedidos por cliente) num
   `Set` do Redis. Note que você NÃO mexeu no write side.
2. Apague o read model (`redis-cli FLUSHALL`) e escreva um "reprojetor" que relê o
   event store e reconstrói tudo. Por que isso é seguro?
3. Em que cenário a consistência eventual seria inaceitável para o negócio?

➡️ Próximo: [04 — Event Sourcing](04-event-sourcing.md)

# 01 — Domain-Driven Design (DDD)

> Código de referência: `services/orders/domain/`

DDD tem duas metades. A **estratégica** decide as fronteiras (bounded contexts,
linguagem ubíqua); a **tática** decide os blocos de construção dentro de cada
fronteira (agregados, value objects, eventos). Vamos ver as duas no código.

## 1. DDD estratégico: Bounded Contexts e Linguagem Ubíqua

Cada contexto fala sua própria **linguagem ubíqua** — os mesmos termos usados por
devs e especialistas do negócio. "Pedido" (`Order`) no contexto `orders` tem ciclo
de vida e invariantes; no `shipping`, "pedido" é só um id a despachar. **O mesmo
nome significa coisas diferentes em contextos diferentes** — e tudo bem, desde que
a fronteira seja explícita.

A tradução entre o que é interno e o que cruza a fronteira é feita por eventos de
integração (módulo `contracts`) — um **Published Language**. Ver
[`IntegrationEventMapper`](../services/orders/src/main/java/com/study/ecommerce/orders/application/service/IntegrationEventMapper.java):
ele é a camada Anti-Corruption que impede o modelo interno de vazar.

## 2. Value Object

Objeto **sem identidade**, definido só pelos seus valores e **imutável**.

`OrderItem` ([código](../services/orders/src/main/java/com/study/ecommerce/orders/domain/model/OrderItem.java)):

```java
public record OrderItem(String sku, int quantity, long unitPriceCents) {
    public OrderItem {
        if (quantity <= 0) throw new DomainException("Quantidade deve ser maior que zero");
        // ...validações
    }
    public long subtotalCents() { return (long) quantity * unitPriceCents; }
}
```

Pontos-chave:
- **Always-valid**: o construtor compacto torna *impossível* existir um item inválido.
- **Imutável**: `record`. Não há setter; "mudar" é criar outro.
- **Dinheiro em centavos** (`long`), nunca `double` — evita erro de arredondamento.

`OrderId` é um value object de identidade ("tiny type"): tipar o id evita confundir
`orderId` com `customerId`. O compilador vira seu aliado.

## 3. Aggregate e Aggregate Root

Um **agregado** é o **limite de consistência transacional**: objetos que mudam
juntos e mantêm invariantes. A **raiz** é o único ponto de entrada — você nunca
altera o miolo por fora.

`Order` ([código](../services/orders/src/main/java/com/study/ecommerce/orders/domain/model/Order.java))
é a raiz. Repare no padrão **"decide, depois aplica"**:

```java
public void cancel(String reason) {
    if (status == OrderStatus.CONFIRMED)            // 1. DECIDE (valida invariante)
        throw new DomainException("Pedido confirmado não pode ser cancelado");
    if (status == OrderStatus.CANCELLED) return;    //    idempotência
    causes(new OrderCancelledEvent(...));           // 2. registra o FATO (não muta direto)
}

protected void apply(DomainEvent event) {           // 3. APLICA (única função que muta)
    if (event instanceof OrderCancelledEvent) this.status = OrderStatus.CANCELLED;
    // ...
}
```

Por que separar `decide` de `apply`? Porque `apply` também roda no **replay** do
event sourcing (docs/04). Se a mutação só acontece em `apply`, "executar um comando"
e "reconstruir do histórico" produzem exatamente o mesmo estado.

## 4. Domain Events

Um **evento de domínio** é um fato no passado, imutável: `OrderPlaced`,
`OrderConfirmed`. Nome no particípio. Eles são a espinha dorsal de tudo que vem
depois — são o que o event store guarda e o que vira evento de integração no Kafka.

## 5. Modelo rico vs. anêmico

Um modelo **anêmico** seria `Order` com getters/setters e a lógica num "service".
Aqui o modelo é **rico**: a regra mora no agregado. O `PlaceOrderService`
([código](../services/orders/src/main/java/com/study/ecommerce/orders/application/service/PlaceOrderService.java))
é fino de propósito — ele orquestra, não decide.

## 6. Invariantes vs. validação de entrada

São coisas diferentes, em camadas diferentes:
- **Validação de entrada** (sintática): o request está bem formado? → `PlaceOrderRequest`
  com `@NotBlank/@Positive` (camada web).
- **Invariante de negócio** (semântica): a operação é válida segundo as regras? →
  `Order` lançando `DomainException`.

## 7. Exercícios

1. Adicione um value object `Money` que encapsula `cents` + `currency` e proíbe
   somar moedas diferentes. Onde a invariante deve morar?
2. Acrescente a regra "um pedido não pode passar de R$ 50.000". Em qual método?
3. Por que `apply()` não pode chamar um repositório ou publicar um evento?

➡️ Próximo: [02 — Arquitetura Hexagonal](02-arquitetura-hexagonal.md)

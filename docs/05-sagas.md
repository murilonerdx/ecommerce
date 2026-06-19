# 05 — Sagas (transações distribuídas)

> Código de referência: `services/order-saga/`

## 1. O problema: não existe ACID entre serviços

Estoque, pagamento e envio têm bancos separados. Não há `BEGIN...COMMIT` que
abranja os três. Então como manter consistência quando um deles falha no meio?

Resposta: uma **saga** — uma sequência de transações locais, onde cada passo tem uma
**compensação** que desfaz seu efeito de forma semântica. Não é rollback de
transação (impossível); é "rollback de negócio".

> **Atomicidade clássica:** tudo ou nada, instantâneo.
> **Saga:** todos os passos OU todos os passos seguidos de suas compensações.
> A saga sacrifica **isolamento** (estados intermediários são visíveis) para ganhar
> consistência distribuída sem locks globais.

## 2. Orquestração vs. Coreografia

| | Orquestração (nosso caso) | Coreografia |
|---|---|---|
| Quem decide o próximo passo | um **orquestrador** central | cada serviço reage a eventos |
| Fluxo | explícito, num lugar só | emergente, espalhado |
| Acoplamento | orquestrador conhece todos | serviços desacoplados |
| Debug | fácil (um log conta a história) | difícil (precisa correlacionar) |
| Risco | orquestrador vira gargalo/God object | "saga implícita" difícil de enxergar |

Escolhemos **orquestração** por ser mais didática: o
[`OrderSagaOrchestrator`](../services/order-saga/src/main/java/com/study/ecommerce/ordersaga/application/OrderSagaOrchestrator.java)
conta a história inteira em um arquivo.

## 3. A máquina de estados

[`SagaState`](../services/order-saga/src/main/java/com/study/ecommerce/ordersaga/domain/SagaState.java):

```
 Caminho feliz:
   STARTED → STOCK_RESERVED → PAYMENT_APPROVED → SHIPPING_SCHEDULED → COMPLETED

 Compensação:
   STARTED        --StockRejected-->                          CANCELLED
   STOCK_RESERVED --PaymentDeclined--> COMPENSATING ---------> CANCELLED
                                       (ReleaseStock + CancelOrder)
```

Cada método do orquestrador é uma **transição**, disparada por um evento de resposta
e produzindo o próximo comando:

```java
public void onPaymentDeclined(PaymentMessages.PaymentDeclined event) {
    sagas.updateState(event.orderId(), SagaState.COMPENSATING);
    // COMPENSA o passo já efetivado (a reserva de estoque):
    publisher.publish(INVENTORY_COMMANDS, ..., new ReleaseStock(...));
    publisher.publish(ORDERS_COMMANDS,    ..., new CancelOrder(...));
    sagas.updateState(event.orderId(), SagaState.CANCELLED);
}
```

## 4. Compensação = desfazer semântico

| Passo | Ação | Compensação |
|---|---|---|
| Reservar estoque | `ReserveStock` → decrementa contador | `ReleaseStock` → incrementa de volta |
| Cobrar | `ProcessPayment` | `RefundPayment` (exercício — não modelado) |
| Agendar envio | `ScheduleShipping` | `CancelShipping` |

Compensação **não é** "voltar no tempo". Se você cobrou e depois estornou, o
extrato mostra as duas operações. É consistência **eventual** e **auditável**, não
mágica.

## 5. Por que a saga é DURÁVEL (estado no Postgres)

Se o orquestrador reiniciar no meio de um checkout, ele não pode esquecer onde
parou. Por isso o estado vive em `saga.order_saga`
([`JdbcSagaRepository`](../services/order-saga/src/main/java/com/study/ecommerce/ordersaga/infrastructure/JdbcSagaRepository.java)).
Guardamos também o **payload** (itens, valor) porque a compensação precisa dele
(`ReleaseStock` precisa saber o que liberar).

## 6. Idempotência é obrigatória

O Kafka entrega "ao menos uma vez". A mesma resposta (`StockReserved`) pode chegar
duas vezes. Sem proteção, mandaríamos `ProcessPayment` duas vezes. O
[`SagaEventListener`](../services/order-saga/src/main/java/com/study/ecommerce/ordersaga/infrastructure/SagaEventListener.java)
deduplica via `markProcessed(messageId)` (tabela `saga.processed_message`,
`INSERT ... ON CONFLICT DO NOTHING`). Os participantes fazem o mesmo via Redis.

## 7. Simplificações deste lab (e como seriam em produção)

- **Sem outbox na saga.** Publicamos comandos direto no Kafka. Se o processo cair
  entre "salvar estado" e "publicar comando", a saga trava. Em produção, a saga
  também usaria Transactional Outbox (como o `orders` faz). 
- **Sem timeouts.** Um participante que nunca responde deixa a saga pendurada.
  Produção: um scheduler que detecta sagas paradas há X tempo e dispara compensação.
- **Refund não modelado.** `ShippingFailed` após pagamento aprovado deveria estornar.

## 8. 🔬 Experimentos

1. **Caminho feliz:** crie um pedido normal e acompanhe
   `curl localhost:8082/sagas/{orderId}` mudar de estado até `COMPLETED`.
2. **Compensação por pagamento:** crie um pedido com `customerId: "decline-1"`.
   Observe a saga ir a `COMPENSATING → CANCELLED`, o estoque ser devolvido
   (`curl localhost:8084/stock/SKU-CAFE` antes/depois) e o pedido virar `CANCELLED`.
3. **Compensação por estoque:** peça 11+ unidades de `SKU-LIVRO` (só há 10). A saga
   cancela já no primeiro passo (`StockRejected`), sem nem tentar pagamento.
4. **Idempotência:** reenvie manualmente um `StockReserved` (mesmo `messageId`) e
   confirme que a saga ignora a segunda cópia (log "já processada").

➡️ Próximo: [06 — Kafka e Mensageria](06-kafka-e-mensageria.md)

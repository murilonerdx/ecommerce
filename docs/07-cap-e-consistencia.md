# 07 — Teorema CAP e modelos de consistência

> Onde ver: event store (Postgres) vs. read model (Redis); ISR do Kafka; a saga.

## 1. O teorema CAP

Num sistema distribuído com dados replicados, quando ocorre uma **partição de rede**
(P) — nós que não conseguem se falar — você é obrigado a escolher entre:

- **C (Consistency)**: toda leitura vê a escrita mais recente (linearizabilidade).
- **A (Availability)**: todo request recebe resposta (mesmo que dos nós isolados).

Você **não pode ter os dois durante a partição**. Fora de partições, pode ter ambos.
Por isso a leitura moderna do CAP é: **"se particionar, escolha CP ou AP"**.

```
            ┌─ partição de rede acontece ─┐
            ▼                              ▼
   responder com risco de              recusar/bloquear para
   dado velho  → AP                    não divergir → CP
   (disponível, eventualmente          (consistente, mas
    consistente)                        indisponível no lado isolado)
```

## 2. PACELC: a parte que o CAP esquece

CAP só fala de quando HÁ partição. **PACELC** completa: *if Partition then A or C,
**Else** (operação normal) **L**atency or **C**onsistency*. Ou seja: mesmo sem
falhas, replicação síncrona (mais consistente) custa **latência**; assíncrona (menos
consistente) é mais rápida. Quase todo design é um ponto nesse espectro.

## 3. Onde cada peça do nosso sistema cai

| Componente | Tende a | Por quê |
|---|---|---|
| **PostgreSQL** (primário) | **CP** | Um primário serializa as escritas; numa partição, réplicas não viram primário sozinhas sem perder consistência. |
| **Redis** (single/replica) | **AP** | Otimiza disponibilidade e latência; réplica pode servir dado levemente atrasado. |
| **Kafka** (acks, ISR) | **ajustável** | Com `acks=all` + `min.insync.replicas` tende a CP; com `acks=1` tende a AP. Ver docs/09. |
| **A saga** | **BASE** | Aceita estados intermediários (eventualmente consistentes) e converge por compensação. |

## 4. ACID vs. BASE

- **ACID** (um banco): Atomicidade, Consistência, Isolamento, Durabilidade. Forte,
  mas não escala entre serviços.
- **BASE** (sistemas distribuídos): **B**asically **A**vailable, **S**oft state,
  **E**ventually consistent. É a filosofia da nossa saga: o sistema fica disponível,
  os estados são "moles" (mudam por mensagens em trânsito) e **convergem** no fim.

A frase para guardar: *"a consistência forte não escala horizontalmente de graça;
sistemas distribuídos trocam consistência imediata por disponibilidade e
particionabilidade, e recuperam a consistência ao longo do tempo."*

## 5. Consistência eventual no nosso código — concretamente

`POST /orders` grava no event store (forte, ACID, dentro do Postgres). Mas o **read
model** (Redis) só reflete depois de: outbox → Kafka → projeção. Essa janela é
**consistência eventual** entre dois armazenamentos. O sistema escolheu **A**: o
`POST` responde já (disponível), e a leitura converge em milissegundos.

Da mesma forma, durante a saga, o pedido fica `PENDING` enquanto estoque/pagamento/
envio acontecem. Um observador externo vê esse estado intermediário — isolamento
sacrificado, consistência recuperada no `COMPLETED`/`CANCELLED`.

## 6. Níveis de consistência (vocabulário)

Do mais forte ao mais fraco:
- **Linearizável** — como se houvesse uma cópia única, em tempo real (Postgres primário).
- **Sequencial / causal** — ordem preservada; usamos **causal** ao particionar o
  Kafka por `orderId` (eventos do mesmo pedido em ordem).
- **Read-your-writes / monotônica** — garantias de sessão (não temos read-your-writes
  imediato no GET — ver docs/03).
- **Eventual** — converge se as escritas pararem (read model, saga).

## 7. Exercícios

1. Crie um pedido e meça a janela de inconsistência entre `POST` e o `GET` refletir.
   Qual letra do CAP/PACELC você está exercendo?
2. Pare o Redis. O `POST /orders` ainda funciona? E o `GET`? Qual ficou indisponível
   e por quê (qual lado do CQRS depende de quê)?
3. Argumente: por que usar Postgres (CP) para o event store e Redis (AP) para o read
   model é uma escolha **deliberada**, e não acidental?

➡️ Próximo: [08 — Raft e Consenso](08-raft-e-consenso.md)

# 09 — Replicação e Particionamento

> Onde ver: tópicos do Kafka (partições + ISR) e o event store/saga no Postgres.

Dois eixos ortogonais de escalar e tolerar falhas:

- **Particionamento (sharding)**: dividir os dados em pedaços disjuntos → escala de
  **capacidade** e **throughput**.
- **Replicação**: copiar cada pedaço em vários nós → **tolerância a falhas** e escala
  de **leitura**.

Quase todo sistema distribuído combina os dois.

## 1. Particionamento

### No Kafka
Um tópico tem N **partições**. Cada mensagem vai para `hash(key) % N`. Consequências:
- **Throughput**: N partições podem ser produzidas/consumidas em paralelo por até N
  consumidores do mesmo grupo.
- **Ordem**: garantida só **dentro** da partição. Por isso a **escolha da key importa
  muito**. Usamos `orderId` → eventos do mesmo pedido ficam juntos e ordenados; de
  pedidos diferentes, paralelizam.
- **Hot partitions**: uma key muito frequente concentra carga numa partição. Escolher
  a key é um trade-off entre ordem e distribuição uniforme.

### Estratégias de particionamento (geral)
- **Por hash** (Kafka): distribui uniforme, mas range queries ficam caras.
- **Por range** (ex.: A–M, N–Z): bom para range queries, risco de hotspots.
- **Por diretório/lookup**: um serviço mapeia chave→shard (flexível, ponto extra de falha).

### Rebalanceamento
Ao mudar o nº de partições/nós, dados precisam se mover. **Consistent hashing**
minimiza o quanto se move (só ~1/N das chaves) — usado por Cassandra, Dynamo, etc.

## 2. Replicação

### No Kafka: líder, seguidores e ISR
Cada partição tem um **fator de replicação** (RF). Uma réplica é a **líder** (recebe
escritas); as outras são **seguidoras** que copiam o log. O conjunto de réplicas
"em dia" é o **ISR** (*In-Sync Replicas*).

```
 Partição 0 (RF=3):   [Líder b1] ← b2 (ISR) ← b3 (ISR)
   produtor escreve no líder; seguidores buscam e replicam
```

Durabilidade vs. latência via `acks`:

| `acks` | Confirma quando | Durabilidade | Latência |
|---|---|---|---|
| `0` | nem espera | baixa | mínima |
| `1` | líder gravou | média (perde se líder cair antes de replicar) | baixa |
| `all` | **todo o ISR** gravou | alta | maior |

Combine `acks=all` com `min.insync.replicas=2`: o líder só aceita a escrita se ao
menos 2 réplicas estiverem em dia. Se o líder cair, uma réplica do ISR assume **sem
perder dados committed** — é o "quorum" do docs/08 aplicado a dados.

> No nosso lab há **1 broker**, logo RF=1 (os tópicos internos forçam RF=1). É o
> mínimo para estudar; **não** tolera falha. Em produção: RF≥3.

### No PostgreSQL
- **Primário-réplica (streaming replication)**: o primário envia o WAL para réplicas.
  - **Assíncrona** (padrão): rápido, mas uma réplica pode estar atrás → risco de
    perder as últimas transações num failover (AP-ish, PACELC→L).
  - **Síncrona**: o commit espera a réplica confirmar → sem perda, mais latência
    (CP-ish, PACELC→C).
- **Read replicas**: escala leitura mandando SELECTs para réplicas (aceitando lag).
  Casa perfeitamente com CQRS: as queries poderiam ir para réplicas.
- **Failover**: promover uma réplica a primário exige cuidado para não criar
  "split-brain" (dois primários) — geralmente coordenado por um quorum (Patroni+etcd,
  que por baixo usa Raft).

## 3. Como isso conversa com o nosso design

- O **event store** particiona naturalmente por `aggregate_id` (cada pedido é um
  stream independente) — pronto para sharding horizontal se um dia precisar.
- A **key = orderId** no Kafka garante ordem causal por pedido mesmo com várias
  partições.
- O **read model** no Redis é uma "réplica" desnormalizada e descartável da verdade
  do event store: pode ser reconstruída, replicada e escalada à parte.

## 4. Exercícios

1. Descreva o tópico e veja líder/réplicas/ISR:
   `docker exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --describe --topic orders.events`.
   Com 1 broker, quantas réplicas? Qual o ISR?
2. Recrie `orders.events` com 6 partições. Crie 100 pedidos e conte mensagens por
   partição. A distribuição por `orderId` é uniforme?
3. Projete (no papel) este sistema com RF=3 e `min.insync.replicas=2`. Quantos
   brokers você pode perder sem indisponibilizar a escrita?
4. Por que o particionamento por `orderId` é melhor que por `customerId` para a
   ordem dos eventos de um pedido?

➡️ Próximo: [10 — Observabilidade / OpenTelemetry](10-observabilidade-opentelemetry.md)

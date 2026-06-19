# 08 — Raft e Consenso Distribuído

> Onde ver: Kafka em modo **KRaft** no `infra/docker-compose.yml` (controllers).

## 1. O problema do consenso

Vários nós precisam **concordar sobre um valor** (ou sobre a ordem de uma sequência
de comandos) mesmo que alguns falhem ou a rede atrase. É o problema mais fundamental
de sistemas distribuídos. Aplicações: eleger um líder, decidir quem é o "primário",
ordenar um log replicado de forma idêntica em todos os nós.

A teoria diz (FLP): em uma rede **assíncrona**, é impossível garantir consenso com
total certeza se houver falhas. Algoritmos práticos como **Raft** e **Paxos**
contornam isso com timeouts e exigindo apenas uma **maioria (quorum)** viva.

## 2. Raft em 5 minutos

Raft replica um **log de comandos** de forma idêntica em N nós. Cada nó está em um de
três papéis: **Leader**, **Follower** ou **Candidate**.

### Eleição de líder
- O tempo é dividido em **terms** (mandatos), numerados.
- Cada follower tem um **timeout de eleição** aleatório. Se não ouvir o líder nesse
  tempo, vira **candidate**, incrementa o term e pede votos.
- Um nó vota em **no máximo um** candidato por term. Quem recebe votos da **maioria**
  vira **leader** e passa a mandar **heartbeats**.
- O timeout aleatório evita que todos virem candidatos juntos (evita empates
  perpétuos).

### Replicação do log
- Clientes mandam comandos ao **leader**. Ele anexa ao seu log e replica via
  `AppendEntries` aos followers.
- Quando a **maioria** confirma ter gravado a entrada, ela é considerada
  **committed** e aplicada à máquina de estados. O líder responde ao cliente.
- Uma entrada committed nunca é perdida: como exigiu maioria, qualquer líder futuro
  (que também precisa de maioria de votos) necessariamente a tem.

### Por que MAIORIA (quorum)?
Com `2f+1` nós você tolera `f` falhas. Dois quoruns de maioria **sempre se
intersectam** em pelo menos um nó — esse nó carrega a informação committed para o
novo líder. É por isso que se usa **número ímpar** de nós:

| Nós | Maioria | Tolera falhas |
|---|---|---|
| 1 | 1 | 0 |
| 3 | 2 | 1 |
| 5 | 3 | 2 |

(4 nós toleram as mesmas 1 falha que 3, mas com mais custo — daí preferir ímpar.)

## 3. KRaft: o Kafka adotou Raft

Antes, o Kafka usava o **Zookeeper** para guardar metadados (qual broker é líder de
cada partição, configs, ACLs). Desde as versões recentes, o Kafka usa **KRaft**
(*Kafka Raft*): um grupo de **controllers** mantém os metadados como um **log
replicado por Raft**. Um controller é o **líder ativo**; se ele cair, os demais
elegem outro por Raft (eleição como na seção 2).

No nosso `docker-compose.yml`:

```yaml
KAFKA_PROCESS_ROLES: broker,controller          # este nó é os dois papéis
KAFKA_CONTROLLER_QUORUM_VOTERS: 1@kafka:9093     # o "quorum" de controllers
KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER       # porta dedicada ao tráfego Raft
```

Rodamos **1 controller** (quorum de 1) por simplicidade — tolera **0** falhas. Para
alta disponibilidade você usaria **3**:

```yaml
KAFKA_CONTROLLER_QUORUM_VOTERS: 1@k1:9093,2@k2:9093,3@k3:9093
```

aí o cluster sobrevive à perda de 1 controller (maioria 2 de 3).

## 4. Dois níveis de "líder" no Kafka — não confunda

1. **Líder de metadados (KRaft/Raft)**: entre os *controllers*. Decide a topologia.
2. **Líder de partição (ISR)**: para CADA partição de tópico, um broker é o líder das
   escritas e os outros são réplicas seguidoras. Isso é replicação de dados, não
   Raft puro — detalhado em [09 — Replicação](09-replicacao-e-particionamento.md).

## 5. 🔬 Experimentos

1. Veja o estado do quorum de metadados:
   `docker exec kafka /opt/kafka/bin/kafka-metadata-quorum.sh --bootstrap-server localhost:9092 describe --status`.
   Observe `LeaderId`, `CurrentTerm` (o "term" do Raft!) e o `HighWatermark`.
2. (Avançado) Suba um compose com 3 controllers, derrube o líder e acompanhe o
   `CurrentTerm` incrementar e um novo `LeaderId` surgir — você acabou de ver uma
   eleição Raft acontecer.
3. Relacione: por que um cluster KRaft com 2 controllers é uma **má** ideia? (Dica:
   maioria de 2 é 2 → tolera 0 falhas, igual a 1 nó, com o dobro do custo.)

## 6. Consenso aparece em mais lugares

O mesmo princípio (quorum/maioria) reaparece no Kafka com `acks=all` +
`min.insync.replicas`, em bancos distribuídos (etcd, CockroachDB, Spanner usam
Raft/Paxos) e em locks distribuídos. Entender Raft é entender a "física" comum por
trás de todos eles.

➡️ Próximo: [09 — Replicação e Particionamento](09-replicacao-e-particionamento.md)

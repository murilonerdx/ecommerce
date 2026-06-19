# 11 — Kubernetes

> Onde ver: `k8s/`

## 1. Por que Kubernetes para este sistema

Temos 5 serviços + 4 infra. Em produção você quer: rodar **N réplicas** de cada
serviço, **reiniciar** o que morre, **escalar** sob carga, **descobrir** serviços por
nome, e fazer **deploy sem downtime**. O Kubernetes (k8s) faz tudo isso de forma
declarativa: você descreve o **estado desejado** e o k8s **reconcilia** a realidade
com ele, continuamente.

## 2. Objetos que usamos e o que cada um ensina

| Objeto | Papel | Conceito |
|---|---|---|
| **Namespace** | isola o projeto (`ecommerce`) | multi-tenancy lógico |
| **Deployment** | roda N réplicas **stateless** (os serviços) | réplicas, rolling update, self-healing |
| **StatefulSet** | infra **stateful** (Postgres, Kafka) | identidade estável + volume por pod |
| **Service** | DNS + load balancing interno | service discovery |
| **ConfigMap** | configuração (env, init.sql) | config externa ao código |
| **HPA** | escala réplicas por CPU | escalabilidade horizontal automática |
| **Probes** | liveness/readiness | self-healing e roteamento seguro |

## 3. Deployment vs. StatefulSet (o ponto que confunde)

- **Deployment** trata pods como gado: intercambiáveis, sem identidade, sem disco
  próprio. Perfeito para serviços **stateless** (orders, saga, payments...). Eles
  guardam estado fora (Postgres/Redis/Kafka), então qualquer réplica atende qualquer
  request.
- **StatefulSet** dá a cada pod **nome estável** (`kafka-0`, `kafka-1`) e **volume
  persistente próprio**. Necessário para infra com identidade/dados — um broker Kafka
  ou um nó Postgres não são intercambiáveis (cada um tem seus dados/seu papel no
  quorum). Liga direto ao docs/08 (Raft) e docs/09 (replicação): a identidade estável
  é o que permite formar quoruns.

## 4. Probes: self-healing na prática

- **liveness**: "o processo travou?" Se falhar, o k8s **mata e reinicia** o pod.
- **readiness**: "está pronto para receber tráfego?" Se falhar, o k8s **tira do
  load balancer** sem matar (ex.: ainda subindo no startup).

Nos manifests usamos `tcpSocket` na porta 8080 (checa se o processo está ouvindo) —
simples e sem dependências extras. **Upgrade de produção:** adicione
`spring-boot-starter-actuator` aos serviços e troque por `httpGet` em
`/actuator/health/liveness` e `/actuator/health/readiness` (o Actuator expõe probes
nativas no Kubernetes), que checam de verdade as dependências (Kafka, banco) antes de
marcar o pod como pronto.

## 5. Como rodar (local: kind ou minikube)

> Pré-requisitos: um cluster local (`kind create cluster`) e `kubectl`.

```bash
# 1. Construa as imagens dos 5 serviços (uma por MODULE) e carregue no cluster kind
for m in orders order-saga payments inventory shipping; do
  docker build --build-arg MODULE=$m -t ecommerce/$m:1.0.0 .
  kind load docker-image ecommerce/$m:1.0.0
done

# 2. Crie o namespace e a config
kubectl apply -f k8s/00-namespace.yaml
kubectl create configmap orders-initdb \
  --from-file=init.sql=infra/postgres/init.sql -n ecommerce
kubectl apply -f k8s/

# 3. Acompanhe
kubectl get pods -n ecommerce -w

# 4. Exponha o orders e teste
kubectl port-forward -n ecommerce svc/orders 8081:8080
curl -X POST http://localhost:8081/orders -H 'Content-Type: application/json' \
  -d '{"customerId":"cust-42","items":[{"sku":"SKU-CAFE","quantity":2,"unitPriceCents":2500}]}'
```

## 6. Escalando e observando

```bash
# Escala manual do consumidor da saga
kubectl scale deployment order-saga -n ecommerce --replicas=3

# O HPA do orders escala sozinho sob CPU (precisa do metrics-server no cluster)
kubectl get hpa -n ecommerce
```

> 🔬 Escale `payments` para 3 réplicas. Como o **consumer group** do Kafka divide as
> partições entre elas? (Relacione com docs/06.) Quantas réplicas adiantam se o
> tópico tem 1 partição?

## 7. O que falta para produção (consciência)

- **Secrets** de verdade (não senha em ConfigMap), preferencialmente com um provider.
- **Kafka/Postgres** em produção: use **operators** (Strimzi para Kafka, CloudNativePG
  para Postgres) em vez dos StatefulSets didáticos daqui — eles cuidam de failover,
  rebalance e backups.
- **Resource requests/limits** ajustados, **PodDisruptionBudgets**, **NetworkPolicies**.
- **Ingress** + TLS para expor o `orders` externamente.

## 8. Exercícios

1. Mate um pod (`kubectl delete pod ...`) e veja o Deployment recriá-lo. Quanto tempo?
2. Faça um rolling update mudando uma env e observe `kubectl rollout status`.
3. Derrube `payments` (réplicas=0), crie pedidos, religue. Os comandos `ProcessPayment`
   ficaram retidos no Kafka e foram processados ao voltar? Por quê?

⬅️ Volte ao [índice (README)](../README.md) e rode os experimentos de cada doc.

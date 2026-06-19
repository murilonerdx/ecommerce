# Kubernetes — deploy do laboratório

> Conceitos explicados em [docs/11-kubernetes.md](../docs/11-kubernetes.md).

## Pré-requisitos

- Um cluster local: `kind create cluster` (ou minikube).
- `kubectl` apontando para esse cluster.
- Para o HPA do `orders`: o `metrics-server` instalado no cluster.

## Passo a passo

```bash
# A partir da RAIZ do repositório.

# 1. Namespace + config
kubectl apply -f k8s/00-namespace.yaml
kubectl apply -f k8s/05-config.yaml

# 2. ConfigMap com o schema do event store (a partir do arquivo de infra)
kubectl create configmap orders-initdb \
  --from-file=init.sql=infra/postgres/init.sql -n ecommerce

# 3. Infraestrutura
kubectl apply -f k8s/10-postgres.yaml
kubectl apply -f k8s/11-redis.yaml
kubectl apply -f k8s/12-kafka.yaml
kubectl apply -f k8s/13-observability.yaml

# 4. Construa as imagens dos serviços e carregue no kind
for m in orders order-saga payments inventory shipping; do
  docker build --build-arg MODULE=$m -t ecommerce/$m:1.0.0 .
  kind load docker-image ecommerce/$m:1.0.0
done

# 5. Serviços
kubectl apply -f k8s/20-orders.yaml
kubectl apply -f k8s/21-order-saga.yaml
kubectl apply -f k8s/22-payments.yaml
kubectl apply -f k8s/23-inventory.yaml
kubectl apply -f k8s/24-shipping.yaml

# 6. Acompanhe a subida
kubectl get pods -n ecommerce -w
```

## Testando

```bash
kubectl port-forward -n ecommerce svc/orders 8081:8080 &
kubectl port-forward -n ecommerce svc/order-saga 8082:8080 &
kubectl port-forward -n ecommerce svc/jaeger 16686:16686 &

curl -X POST http://localhost:8081/orders -H 'Content-Type: application/json' \
  -d '{"customerId":"cust-42","items":[{"sku":"SKU-CAFE","quantity":2,"unitPriceCents":2500}]}'

# Veja a saga avançar e o trace no Jaeger (http://localhost:16686)
```

## Ordem de apply

Os arquivos são numerados (`00` → `24`) na ordem de dependência. `kubectl apply -f k8s/`
aplica todos de uma vez; o k8s reconcilia mesmo que algo suba fora de ordem (os pods
reiniciam até as dependências ficarem prontas).

## Notas de produção

Estes manifests são **didáticos**. Em produção:
- Kafka → [Strimzi operator](https://strimzi.io/); Postgres → [CloudNativePG](https://cloudnative-pg.io/).
- Senhas em **Secret** (não ConfigMap).
- Probes via Actuator (`/actuator/health/liveness`), não `tcpSocket`.
- `PodDisruptionBudget`, `NetworkPolicy`, `Ingress`+TLS, limites ajustados por carga.

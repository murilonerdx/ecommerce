# 10 — Observabilidade com OpenTelemetry

> Onde ver: `Dockerfile` (agente Java), `infra/otel/otel-collector-config.yaml`, Jaeger.

## 1. Por que observabilidade é DIFÍCIL aqui

Num monólito, uma requisição é uma stack trace. No nosso sistema, um único checkout
atravessa: HTTP → orders → Postgres → Kafka → saga → Kafka → inventory → Kafka →
payments → ... De forma **assíncrona**. Sem ferramentas, descobrir "por que o pedido
X travou" é impossível. Observabilidade troca "achismo" por evidência.

Os três pilares: **traces** (a jornada de uma request), **métricas** (agregados:
taxa, latência, erros) e **logs** (eventos pontuais). Aqui focamos em **traces**.

## 2. OpenTelemetry (OTel) — o padrão vendor-neutral

OTel é um padrão aberto (CNCF) de **instrumentação**: APIs, SDKs e um protocolo
(**OTLP**) para emitir telemetria sem amarrar ao backend. Você instrumenta uma vez e
exporta para Jaeger, Tempo, Datadog, etc., trocando só a config.

Conceitos:
- **Span**: uma unidade de trabalho (ex.: "POST /orders", "kafka send", "SELECT").
  Tem início, fim, atributos e um pai.
- **Trace**: uma árvore de spans com o mesmo **traceId** — a jornada completa.
- **Context propagation**: o `traceId` viaja entre serviços (em headers HTTP e
  **headers do Kafka**) para que spans de processos diferentes se juntem no mesmo
  trace. É isso que costura o fluxo assíncrono.

## 3. Como instrumentamos: o agente Java (zero-code)

No `Dockerfile`, baixamos o `opentelemetry-javaagent.jar` e o anexamos via
`-javaagent`. O agente instrumenta **automaticamente** Spring MVC, JDBC, o client do
Kafka e o Redis — **sem mudar uma linha do código de negócio**. Ele inclusive injeta
e lê o trace context nos headers do Kafka, conectando produtor e consumidor.

Config por variáveis de ambiente (no `docker-compose.yml`):

```yaml
OTEL_EXPORTER_OTLP_ENDPOINT: http://otel-collector:4317
OTEL_SERVICE_NAME: orders          # nome do serviço no Jaeger
OTEL_TRACES_EXPORTER: otlp
```

## 4. O Collector: por que não exportar direto pro Jaeger?

Padrão de produção **agent → collector → backend**:

```
 apps (javaagent) ──OTLP──► otel-collector ──OTLP──► Jaeger
```

O [collector](../infra/otel/otel-collector-config.yaml) recebe, faz **batch**,
**retry** e **sampling**, e roteia para um ou mais backends. Trocar Jaeger por outro
backend é mudar só o `exporter` no collector — as apps não sabem nem se importam.

## 5. 🔬 Veja um trace distribuído

1. Suba tudo e crie um pedido (`POST /orders`).
2. Abra **Jaeger**: <http://localhost:16686>.
3. Selecione o serviço `orders` e ache o trace do `POST /orders`.
4. Observe os spans cruzarem o processo: `orders` (HTTP + INSERT no Postgres + kafka
   send) → `order-saga` (consume + kafka send) → `inventory` → `payments` →
   `shipping` → de volta a `orders` (ConfirmOrder). Tudo sob **um traceId**.
5. Repare nos **gaps** entre spans: é a latência assíncrona do Kafka, visível.

> Esse é o "momento mágico" do tracing distribuído: o fluxo que estava espalhado por
> 5 processos e logs separados aparece como **uma árvore** que você lê de cima a baixo.

## 6. O que adicionar a seguir (exercícios)

1. **Span manual de negócio:** no orquestrador, crie um span "saga.compensation" ao
   compensar, com atributos `order.id` e `reason`. (Use a API do OTel.)
2. **Métricas:** habilite `OTEL_METRICS_EXPORTER=otlp` e um backend (Prometheus) para
   ver taxa de pedidos e latência da projeção.
3. **Correlação de logs:** inclua `traceId`/`spanId` no padrão de log (MDC) para pular
   do trace ao log exato.
4. Force uma compensação (cliente "decline-1") e ache o trace. Onde o caminho diverge
   do happy path?

➡️ Próximo: [11 — Kubernetes](11-kubernetes.md)

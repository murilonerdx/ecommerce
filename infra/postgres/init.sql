-- =============================================================================
--  init.sql — executado UMA vez, na primeira inicialização do Postgres.
-- =============================================================================
--  Schema-per-context: cada bounded context isola suas tabelas em um schema.
--  Aqui só `orders` (event store) e `saga` precisam de durabilidade no Postgres.
--  Inventory/payments/shipping usam Redis (veja docs/07-cap).
-- =============================================================================

CREATE SCHEMA IF NOT EXISTS orders;
CREATE SCHEMA IF NOT EXISTS saga;

-- -----------------------------------------------------------------------------
--  EVENT STORE — a ÚNICA fonte da verdade do write side (Event Sourcing).
--  O estado de um agregado NÃO é guardado; ele é DERIVADO do replay dos eventos.
--
--  PK (aggregate_id, sequence_no) faz duas coisas ao mesmo tempo:
--   1. Ordena os eventos de cada agregado (o "stream").
--   2. Implementa CONCORRÊNCIA OTIMISTA: se dois writers tentarem gravar a
--      versão N do mesmo agregado, o segundo viola a PK e falha (sem locks).
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS orders.event_store (
    aggregate_id   UUID         NOT NULL,
    aggregate_type VARCHAR(100) NOT NULL,
    sequence_no    BIGINT       NOT NULL,          -- versão do agregado (1,2,3...)
    event_type     VARCHAR(200) NOT NULL,          -- ex.: OrderPlaced, OrderConfirmed
    payload        JSONB        NOT NULL,          -- corpo do evento
    metadata       JSONB        NOT NULL DEFAULT '{}'::jsonb,
    occurred_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (aggregate_id, sequence_no)
);

-- Para reconstruir projeções varrendo todos os eventos por tipo/ordem temporal.
CREATE INDEX IF NOT EXISTS idx_event_store_type
    ON orders.event_store (aggregate_type, occurred_at);

-- -----------------------------------------------------------------------------
--  OUTBOX transacional — resolve o "dual write problem".
--  Não dá para gravar no Postgres E publicar no Kafka atomicamente (são dois
--  sistemas). Solução: gravamos o evento NO event_store e uma cópia NA outbox
--  dentro da MESMA transação. Um "relay" lê a outbox e publica no Kafka,
--  marcando published_at. Garante "at-least-once" sem perder eventos.
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS orders.outbox (
    id            BIGSERIAL    PRIMARY KEY,
    aggregate_id  UUID         NOT NULL,
    topic         VARCHAR(120) NOT NULL,
    event_type    VARCHAR(200) NOT NULL,
    payload       JSONB        NOT NULL,
    headers       JSONB        NOT NULL DEFAULT '{}'::jsonb,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    published_at  TIMESTAMPTZ
);

-- Índice parcial: só as linhas ainda NÃO publicadas. O relay faz polling barato.
CREATE INDEX IF NOT EXISTS idx_outbox_unpublished
    ON orders.outbox (id) WHERE published_at IS NULL;

-- -----------------------------------------------------------------------------
--  READ MODEL durável (projeção CQRS).
--  O read model "quente" vive no Redis (baixa latência); aqui mantemos uma cópia
--  durável no Postgres para sobreviver a flush do Redis e permitir reconstrução.
--  `version` carrega o sequence_no do último evento aplicado → idempotência da
--  projeção (não reaplica um evento já visto).
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS orders.order_view (
    order_id    UUID         PRIMARY KEY,
    customer_id VARCHAR(100) NOT NULL,
    status      VARCHAR(40)  NOT NULL,
    total_cents BIGINT       NOT NULL,
    items       JSONB        NOT NULL,
    version     BIGINT       NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- -----------------------------------------------------------------------------
--  SAGA — estado persistente de cada instância da saga de checkout.
--  Orquestrador stateful: se o serviço reiniciar no meio de um checkout, ele
--  recarrega o estado daqui e continua de onde parou.
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS saga.order_saga (
    saga_id     UUID         PRIMARY KEY,
    order_id    UUID         NOT NULL UNIQUE,
    state       VARCHAR(40)  NOT NULL,            -- STARTED, STOCK_RESERVED, ...
    payload     JSONB        NOT NULL DEFAULT '{}'::jsonb,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Tabela de mensagens já processadas (idempotência do consumidor da saga).
CREATE TABLE IF NOT EXISTS saga.processed_message (
    message_id  UUID         PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

package com.study.ecommerce.buildingblocks.ddd;

import java.time.Instant;
import java.util.UUID;

/**
 * Marcador para EVENTOS DE DOMÍNIO.
 *
 * <p>Um evento de domínio representa <b>algo relevante que ACONTECEU no passado</b>
 * dentro de um bounded context. Por isso o nome é sempre no particípio:
 * {@code OrderPlaced}, {@code PaymentApproved}, {@code StockReserved}. Eventos são
 * <b>imutáveis</b> e <b>fatos</b> — não podem ser recusados, só reagidos.</p>
 *
 * <p>No Event Sourcing, a sequência de eventos de um agregado <b>É</b> o estado:
 * {@code estadoAtual = fold(aplica, estadoInicial, historicoDeEventos)}.</p>
 *
 * <p>Implementações concretas devem ser {@code record}s (imutáveis por natureza).
 * Cada evento carrega um {@link #eventId()} (para idempotência) e o instante em que
 * ocorreu.</p>
 */
public interface DomainEvent {

    /** Identidade única do evento — base para deduplicação/idempotência. */
    UUID eventId();

    /** Momento em que o fato ocorreu (não o momento em que foi persistido). */
    Instant occurredAt();
}

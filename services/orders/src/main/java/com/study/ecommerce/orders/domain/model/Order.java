package com.study.ecommerce.orders.domain.model;

import com.study.ecommerce.buildingblocks.ddd.AggregateRoot;
import com.study.ecommerce.buildingblocks.ddd.DomainEvent;
import com.study.ecommerce.buildingblocks.ddd.DomainException;
import com.study.ecommerce.orders.domain.event.OrderCancelledEvent;
import com.study.ecommerce.orders.domain.event.OrderConfirmedEvent;
import com.study.ecommerce.orders.domain.event.OrderPlacedEvent;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * AGREGADO Order — a raiz de consistência do contexto de Pedidos.
 *
 * <p><b>Padrão "decide, depois aplica"</b> (típico de Event Sourcing):</p>
 * <ol>
 *   <li>O método de negócio (ex.: {@link #confirm()}) <b>DECIDE</b>: valida as
 *       invariantes contra o estado atual. Se inválido, lança {@link DomainException}.</li>
 *   <li>Se válido, ele NÃO altera campos diretamente; chama {@code causes(evento)},
 *       que delega a {@link #apply(DomainEvent)} a mutação do estado.</li>
 * </ol>
 *
 * <p>O mesmo {@link #apply(DomainEvent)} é usado no {@code replay} (reconstrução a
 * partir do histórico). Logo, "executar um comando novo" e "reconstruir do zero"
 * convergem para o mesmo estado — garantia central do Event Sourcing.</p>
 */
public class Order extends AggregateRoot<OrderId> {

    private OrderId id;
    private String customerId;
    private List<OrderItem> items;
    private OrderStatus status;

    /** Construtor vazio: usado pelo repositório para reconstruir via {@code replay}. */
    public Order() {
    }

    // ----------------------------- Comandos de negócio --------------------------

    /**
     * Cria um novo pedido (fábrica). Valida invariantes de criação e emite
     * {@link OrderPlacedEvent}.
     */
    public static Order place(OrderId id, String customerId, List<OrderItem> items) {
        if (customerId == null || customerId.isBlank()) {
            throw new DomainException("Pedido precisa de um cliente");
        }
        if (items == null || items.isEmpty()) {
            throw new DomainException("Pedido precisa de ao menos um item");
        }
        Order order = new Order();
        order.causes(new OrderPlacedEvent(
                UUID.randomUUID(), id.toString(), customerId, List.copyOf(items), Instant.now()));
        return order;
    }

    /** Confirma o pedido. Idempotente; recusa confirmar um pedido cancelado. */
    public void confirm() {
        if (status == OrderStatus.CANCELLED) {
            throw new DomainException("Pedido cancelado não pode ser confirmado");
        }
        if (status == OrderStatus.CONFIRMED) {
            return; // idempotência: re-confirmar não gera novo evento
        }
        causes(new OrderConfirmedEvent(UUID.randomUUID(), id.toString(), Instant.now()));
    }

    /** Cancela o pedido. Idempotente; recusa cancelar um pedido já confirmado. */
    public void cancel(String reason) {
        if (status == OrderStatus.CONFIRMED) {
            throw new DomainException(
                    "Pedido confirmado não pode ser cancelado (exigiria fluxo de devolução)");
        }
        if (status == OrderStatus.CANCELLED) {
            return; // idempotência
        }
        causes(new OrderCancelledEvent(
                UUID.randomUUID(), id.toString(),
                reason == null ? "não informado" : reason, Instant.now()));
    }

    // ------------------------- Aplicação de eventos (mutação) -------------------

    @Override
    protected void apply(DomainEvent event) {
        if (event instanceof OrderPlacedEvent e) {
            this.id = OrderId.of(e.orderId());
            this.customerId = e.customerId();
            this.items = e.items();
            this.status = OrderStatus.PENDING;
        } else if (event instanceof OrderConfirmedEvent) {
            this.status = OrderStatus.CONFIRMED;
        } else if (event instanceof OrderCancelledEvent) {
            this.status = OrderStatus.CANCELLED;
        } else {
            throw new IllegalStateException(
                    "Evento desconhecido para Order: " + event.getClass().getSimpleName());
        }
    }

    // --------------------------------- Consultas --------------------------------

    @Override
    public OrderId id() {
        return id;
    }

    public String customerId() {
        return customerId;
    }

    public List<OrderItem> items() {
        return items;
    }

    public OrderStatus status() {
        return status;
    }

    /** Total do pedido = soma dos subtotais dos itens (regra de negócio derivada). */
    public long totalCents() {
        return items.stream().mapToLong(OrderItem::subtotalCents).sum();
    }
}

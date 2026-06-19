package com.study.ecommerce.contracts;

/**
 * Nomes dos TÓPICOS Kafka, centralizados para produtores e consumidores não
 * divergirem (um typo em string seria um bug silencioso de integração).
 *
 * <p>Convenção: {@code <contexto>.events} para FATOS publicados pelo dono do
 * contexto, e {@code <contexto>.commands} para INTENÇÕES enviadas a ele por outro
 * serviço (tipicamente a saga). Essa separação reforça quem é a autoridade de
 * cada tópico.</p>
 */
public final class Topics {

    private Topics() {
    }

    /** Fatos publicados pelo serviço ORDERS (OrderPlaced, OrderConfirmed...). */
    public static final String ORDERS_EVENTS = "orders.events";
    /** Comandos enviados ao ORDERS pela saga (ConfirmOrder, CancelOrder). */
    public static final String ORDERS_COMMANDS = "orders.commands";

    /** Comandos enviados ao INVENTORY pela saga (ReserveStock, ReleaseStock). */
    public static final String INVENTORY_COMMANDS = "inventory.commands";
    /** Fatos publicados pelo INVENTORY (StockReserved, StockRejected). */
    public static final String INVENTORY_EVENTS = "inventory.events";

    /** Comandos enviados ao PAYMENTS pela saga (ProcessPayment, RefundPayment). */
    public static final String PAYMENTS_COMMANDS = "payments.commands";
    /** Fatos publicados pelo PAYMENTS (PaymentApproved, PaymentDeclined). */
    public static final String PAYMENTS_EVENTS = "payments.events";

    /** Comandos enviados ao SHIPPING pela saga (ScheduleShipping). */
    public static final String SHIPPING_COMMANDS = "shipping.commands";
    /** Fatos publicados pelo SHIPPING (ShippingScheduled, ShippingFailed). */
    public static final String SHIPPING_EVENTS = "shipping.events";
}

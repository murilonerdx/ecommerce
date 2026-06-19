package com.study.ecommerce.orders.application.port.out;

/**
 * PORT DE SAÍDA: a TRANSACTIONAL OUTBOX.
 *
 * <p>O caso de uso, dentro da MESMA transação em que grava os eventos no event
 * store, enfileira aqui os eventos de integração a publicar. Um relay assíncrono os
 * envia ao Kafka depois. Isso resolve o "dual write problem": ou tudo é gravado
 * (evento + outbox) ou nada — nunca um evento sem sua publicação pendente.</p>
 */
public interface OutboxPort {

    /**
     * Enfileira um evento de integração para publicação confiável.
     *
     * @param topic            tópico Kafka de destino
     * @param key              chave de particionamento (orderId → ordem por pedido)
     * @param integrationEvent objeto do pacote {@code contracts}, serializado em JSON
     */
    void enqueue(String topic, String key, Object integrationEvent);
}

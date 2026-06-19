package com.study.ecommerce.buildingblocks.messaging;

/**
 * PORT de publicação de mensagens de integração (eventos/comandos entre serviços).
 *
 * <p>O adapter concreto usa Kafka, mas o código de aplicação só conhece esta
 * abstração. A {@code key} é importante: o Kafka usa {@code hash(key) % partições}
 * para escolher a partição, garantindo que todas as mensagens de uma mesma chave
 * (ex.: todas do mesmo {@code orderId}) caiam na MESMA partição e sejam entregues
 * em ORDEM. Veja docs/09-replicacao-e-particionamento.</p>
 */
public interface MessagePublisher {

    /**
     * Publica {@code payload} no {@code topic} com a {@code key} de particionamento.
     *
     * @param topic   tópico de destino
     * @param key     chave de particionamento (garante ordem por entidade)
     * @param payload objeto que será serializado (JSON) no corpo da mensagem
     */
    void publish(String topic, String key, Object payload);
}

package com.study.ecommerce.ordersaga.infrastructure;

import com.study.ecommerce.buildingblocks.messaging.MessagePublisher;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * ADAPTER de saída: publica comandos da saga no Kafka.
 *
 * <p>A chave é o {@code orderId}: garante que todos os comandos de um mesmo pedido
 * caiam na mesma partição e mantenham ordem relativa. O {@code JsonSerializer}
 * (configurado no application.yml) adiciona o cabeçalho de tipo para os consumidores
 * reconstruírem o record certo.</p>
 *
 * <p>Simplificação didática: publicamos direto (sem outbox). Isso significa que, se o
 * processo cair entre "gravar o novo estado" e "publicar o comando", a saga pode
 * ficar parada. Em produção, a saga também usaria a Transactional Outbox — exatamente
 * como o serviço orders faz. Veja docs/05-sagas.</p>
 */
@Component
public class KafkaMessagePublisher implements MessagePublisher {

    private final KafkaTemplate<String, Object> kafka;

    public KafkaMessagePublisher(KafkaTemplate<String, Object> kafka) {
        this.kafka = kafka;
    }

    @Override
    public void publish(String topic, String key, Object payload) {
        kafka.send(topic, key, payload);
    }
}

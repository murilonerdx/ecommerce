package com.study.ecommerce.payments;

import com.study.ecommerce.contracts.PaymentMessages;
import com.study.ecommerce.contracts.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Processa o comando {@code ProcessPayment} e responde com aprovação ou recusa.
 *
 * <p><b>Regra de decisão (determinística, para você testar a compensação):</b></p>
 * <ul>
 *   <li>Recusa se o {@code customerId} começa com "decline" → ótimo para FORÇAR o
 *       caminho de compensação da saga (libera estoque + cancela pedido).</li>
 *   <li>Recusa se o valor passa de R$ 5.000,00 (limite fictício de crédito).</li>
 *   <li>Caso contrário, aprova.</li>
 * </ul>
 */
@Component
@KafkaListener(topics = Topics.PAYMENTS_COMMANDS, groupId = "payments")
public class PaymentCommandListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentCommandListener.class);
    private static final long CREDIT_LIMIT_CENTS = 500_000; // R$ 5.000,00

    private final KafkaTemplate<String, Object> kafka;
    private final RedisIdempotency idempotency;

    public PaymentCommandListener(KafkaTemplate<String, Object> kafka, RedisIdempotency idempotency) {
        this.kafka = kafka;
        this.idempotency = idempotency;
    }

    @KafkaHandler
    public void on(PaymentMessages.ProcessPayment command) {
        if (!idempotency.firstTime("payments", command.messageId())) {
            return;
        }

        String declineReason = evaluate(command);
        if (declineReason == null) {
            String transactionId = "txn-" + UUID.randomUUID();
            log.info("Pagamento APROVADO order={} valor={}c txn={}",
                    command.orderId(), command.amountCents(), transactionId);
            kafka.send(Topics.PAYMENTS_EVENTS, command.orderId(),
                    new PaymentMessages.PaymentApproved(
                            UUID.randomUUID(), command.sagaId(), command.orderId(), transactionId));
        } else {
            log.warn("Pagamento RECUSADO order={} motivo={}", command.orderId(), declineReason);
            kafka.send(Topics.PAYMENTS_EVENTS, command.orderId(),
                    new PaymentMessages.PaymentDeclined(
                            UUID.randomUUID(), command.sagaId(), command.orderId(), declineReason));
        }
    }

    @KafkaHandler(isDefault = true)
    public void other(Object payload) {
        log.debug("Mensagem ignorada por payments: {}", payload.getClass());
    }

    /** Retorna o motivo da recusa, ou {@code null} se aprovado. */
    private String evaluate(PaymentMessages.ProcessPayment command) {
        if (command.amountCents() <= 0) {
            return "valor inválido";
        }
        if (command.customerId() != null && command.customerId().toLowerCase().startsWith("decline")) {
            return "cliente em lista de recusa (teste de compensação)";
        }
        if (command.amountCents() > CREDIT_LIMIT_CENTS) {
            return "acima do limite de crédito";
        }
        return null;
    }
}

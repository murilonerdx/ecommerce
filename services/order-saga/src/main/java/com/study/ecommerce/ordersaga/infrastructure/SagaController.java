package com.study.ecommerce.ordersaga.infrastructure;

import com.study.ecommerce.ordersaga.application.SagaRepository;
import com.study.ecommerce.ordersaga.domain.SagaInstance;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint de INSPEÇÃO da saga — útil para estudo: acompanhe o estado evoluir
 * ({@code STARTED → STOCK_RESERVED → ... → COMPLETED}) enquanto a saga processa.
 *
 * <pre>curl http://localhost:8082/sagas/{orderId}</pre>
 */
@RestController
@RequestMapping("/sagas")
public class SagaController {

    private final SagaRepository sagas;

    public SagaController(SagaRepository sagas) {
        this.sagas = sagas;
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<SagaStatus> get(@PathVariable String orderId) {
        return sagas.findByOrderId(orderId)
                .map(this::toStatus)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    private SagaStatus toStatus(SagaInstance saga) {
        return new SagaStatus(saga.sagaId(), saga.orderId(), saga.state().name());
    }

    public record SagaStatus(String sagaId, String orderId, String state) {
    }
}

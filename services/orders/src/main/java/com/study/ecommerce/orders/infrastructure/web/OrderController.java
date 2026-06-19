package com.study.ecommerce.orders.infrastructure.web;

import com.study.ecommerce.orders.application.OrderNotFoundException;
import com.study.ecommerce.orders.application.port.in.OrderQueries;
import com.study.ecommerce.orders.application.port.in.PlaceOrderCommand;
import com.study.ecommerce.orders.application.port.in.PlaceOrderUseCase;
import com.study.ecommerce.orders.application.query.OrderEventView;
import com.study.ecommerce.orders.application.query.OrderView;
import com.study.ecommerce.orders.domain.model.OrderId;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * ADAPTER DE ENTRADA (driving adapter) HTTP.
 *
 * <p>Repare que o controller NÃO conhece event store, Kafka ou Redis. Ele depende
 * só dos PORTS de entrada ({@link PlaceOrderUseCase}, {@link OrderQueries}). Trocar
 * REST por gRPC seria escrever outro adapter sem tocar na aplicação. Esse é o ganho
 * da Arquitetura Hexagonal.</p>
 *
 * <p>Os endpoints mostram o CQRS na prática:</p>
 * <ul>
 *   <li>{@code POST /orders} → COMMAND (escrita no event store).</li>
 *   <li>{@code GET /orders/{id}} → QUERY no read model (Redis).</li>
 *   <li>{@code GET /orders/{id}/history} → QUERY no event store (auditoria/replay).</li>
 * </ul>
 */
@RestController
@RequestMapping("/orders")
public class OrderController {

    private final PlaceOrderUseCase placeOrder;
    private final OrderQueries queries;

    public OrderController(PlaceOrderUseCase placeOrder, OrderQueries queries) {
        this.placeOrder = placeOrder;
        this.queries = queries;
    }

    @PostMapping
    public ResponseEntity<PlaceOrderResponse> place(@Valid @RequestBody PlaceOrderRequest request) {
        List<PlaceOrderCommand.Item> items = request.items().stream()
                .map(i -> new PlaceOrderCommand.Item(i.sku(), i.quantity(), i.unitPriceCents()))
                .toList();

        OrderId id = placeOrder.placeOrder(new PlaceOrderCommand(request.customerId(), items));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new PlaceOrderResponse(id.toString()));
    }

    @GetMapping("/{id}")
    public OrderView get(@PathVariable String id) {
        return queries.findById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
    }

    @GetMapping("/{id}/history")
    public List<OrderEventView> history(@PathVariable String id) {
        return queries.history(id);
    }
}

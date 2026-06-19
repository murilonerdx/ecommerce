package com.study.ecommerce.inventory;

import com.study.ecommerce.contracts.OrderLine;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Lógica de estoque sobre contadores atômicos no Redis.
 *
 * <p>Cada SKU é uma chave {@code inventory:stock:<sku>}. {@code DECRBY}/{@code INCRBY}
 * são ATÔMICOS no Redis — duas reservas concorrentes do mesmo SKU não "perdem"
 * decrementos (não há race de leitura-modificação-escrita).</p>
 *
 * <p>Limitação didática: a reserva de um pedido com VÁRIOS itens não é atômica como
 * um todo (decrementamos item a item e revertemos em caso de falha). Em produção,
 * um script Lua executaria todos os DECRBY de forma atômica. Veja docs/07-cap.</p>
 */
@Service
public class InventoryService {

    private static final String STOCK_KEY = "inventory:stock:";

    private final StringRedisTemplate redis;

    public InventoryService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** Reserva todos os itens. Retorna o motivo da recusa, ou {@code null} se OK. */
    public String reserve(List<OrderLine> items) {
        List<OrderLine> applied = new ArrayList<>();
        for (OrderLine item : items) {
            Long remaining = redis.opsForValue().decrement(STOCK_KEY + item.sku(), item.quantity());
            if (remaining == null || remaining < 0) {
                // Desfaz este item e todos os anteriores já reservados (compensação local).
                redis.opsForValue().increment(STOCK_KEY + item.sku(), item.quantity());
                rollback(applied);
                return "estoque insuficiente para SKU " + item.sku();
            }
            applied.add(item);
        }
        return null;
    }

    /** Compensação: devolve ao estoque o que havia sido reservado. */
    public void release(List<OrderLine> items) {
        for (OrderLine item : items) {
            redis.opsForValue().increment(STOCK_KEY + item.sku(), item.quantity());
        }
    }

    public long available(String sku) {
        String value = redis.opsForValue().get(STOCK_KEY + sku);
        return value == null ? 0L : Long.parseLong(value);
    }

    /** Semeia o estoque inicial sem sobrescrever um valor já existente. */
    public void seedIfAbsent(String sku, long quantity) {
        redis.opsForValue().setIfAbsent(STOCK_KEY + sku, String.valueOf(quantity));
    }

    private void rollback(List<OrderLine> applied) {
        for (OrderLine done : applied) {
            redis.opsForValue().increment(STOCK_KEY + done.sku(), done.quantity());
        }
    }
}

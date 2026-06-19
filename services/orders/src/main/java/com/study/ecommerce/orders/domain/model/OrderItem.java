package com.study.ecommerce.orders.domain.model;

import com.study.ecommerce.buildingblocks.ddd.DomainException;

/**
 * Item do pedido — VALUE OBJECT imutável.
 *
 * <p>Value Objects não têm identidade própria: dois itens com mesmo SKU, quantidade
 * e preço são iguais. A validação mora no construtor compacto: é IMPOSSÍVEL
 * construir um {@code OrderItem} inválido (quantidade ≤ 0 ou preço negativo). Isso
 * é "always-valid domain model": o objeto nasce consistente e permanece assim.</p>
 *
 * <p>Dinheiro em CENTAVOS (long), nunca {@code double}: ponto flutuante introduz
 * erros de arredondamento inaceitáveis em valores monetários.</p>
 */
public record OrderItem(String sku, int quantity, long unitPriceCents) {

    public OrderItem {
        if (sku == null || sku.isBlank()) {
            throw new DomainException("SKU é obrigatório");
        }
        if (quantity <= 0) {
            throw new DomainException("Quantidade deve ser maior que zero");
        }
        if (unitPriceCents < 0) {
            throw new DomainException("Preço unitário não pode ser negativo");
        }
    }

    public long subtotalCents() {
        return (long) quantity * unitPriceCents;
    }
}

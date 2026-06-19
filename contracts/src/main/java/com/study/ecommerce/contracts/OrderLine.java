package com.study.ecommerce.contracts;

/**
 * Linha de pedido trafegada nas mensagens de integração (não confundir com o
 * Value Object {@code OrderItem} do domínio de orders — este é o DTO "de fio").
 *
 * @param sku            identificador do produto
 * @param quantity       quantidade
 * @param unitPriceCents preço unitário em centavos (evita ponto flutuante p/ dinheiro)
 */
public record OrderLine(String sku, int quantity, long unitPriceCents) {
}

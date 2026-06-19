package com.study.ecommerce.orders.infrastructure.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.List;

/**
 * DTO de entrada do REST. A validação aqui ({@code @NotBlank}, {@code @Positive})
 * é SINTÁTICA (o request está bem formado?). A validação de NEGÓCIO fica no domínio.
 * São responsabilidades distintas e ambas necessárias.
 */
public record PlaceOrderRequest(
        @NotBlank String customerId,
        @NotEmpty @Valid List<Item> items) {

    public record Item(
            @NotBlank String sku,
            @Positive int quantity,
            @PositiveOrZero long unitPriceCents) {
    }
}

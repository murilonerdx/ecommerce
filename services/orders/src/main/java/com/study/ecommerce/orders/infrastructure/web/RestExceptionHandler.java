package com.study.ecommerce.orders.infrastructure.web;

import com.study.ecommerce.buildingblocks.ddd.DomainException;
import com.study.ecommerce.buildingblocks.eventsourcing.ConcurrencyConflictException;
import com.study.ecommerce.orders.application.OrderNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Traduz exceções em respostas HTTP semânticas (usando {@code ProblemDetail},
 * RFC 7807). O mapeamento revela a INTENÇÃO de cada erro:
 *
 * <ul>
 *   <li>{@link DomainException} → 422: a requisição é válida, mas viola uma regra
 *       de negócio (ex.: confirmar pedido cancelado). NÃO é um 500.</li>
 *   <li>{@link OrderNotFoundException} → 404.</li>
 *   <li>{@link ConcurrencyConflictException} → 409: houve corrida de escrita; o
 *       cliente pode recarregar e tentar de novo.</li>
 * </ul>
 */
@RestControllerAdvice
public class RestExceptionHandler {

    @ExceptionHandler(DomainException.class)
    public ProblemDetail onDomain(DomainException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
    }

    @ExceptionHandler(OrderNotFoundException.class)
    public ProblemDetail onNotFound(OrderNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(ConcurrencyConflictException.class)
    public ProblemDetail onConflict(ConcurrencyConflictException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }
}

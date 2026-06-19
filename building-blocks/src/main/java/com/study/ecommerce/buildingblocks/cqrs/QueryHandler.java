package com.study.ecommerce.buildingblocks.cqrs;

/**
 * Handler de uma {@link Query}. Lê do READ MODEL e devolve um DTO de leitura.
 *
 * @param <Q> tipo da query
 * @param <R> tipo do resultado
 */
public interface QueryHandler<Q extends Query<R>, R> {
    R handle(Q query);
}

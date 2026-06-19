package com.study.ecommerce.buildingblocks.cqrs;

/**
 * Marcador para uma QUERY (lado de LEITURA do CQRS).
 *
 * <p>Uma query NUNCA altera estado — é livre de efeitos colaterais. Ela é servida
 * por um READ MODEL otimizado para consulta (no nosso caso, projeções em Redis/
 * Postgres), e não pelo event store. Por isso pode ter um formato totalmente
 * diferente do modelo de escrita.</p>
 *
 * @param <R> tipo do resultado da consulta
 */
public interface Query<R> {
}

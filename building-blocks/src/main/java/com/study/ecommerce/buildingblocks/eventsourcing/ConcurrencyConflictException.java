package com.study.ecommerce.buildingblocks.eventsourcing;

/**
 * Lançada quando um append falha porque o stream avançou desde a leitura
 * (conflito de CONCORRÊNCIA OTIMISTA).
 *
 * <p>Cenário: dois comandos leem o pedido na versão 3 e ambos tentam gravar a
 * versão 4. O primeiro vence; o segundo recebe esta exceção. A resposta correta do
 * handler costuma ser <b>recarregar e tentar de novo</b> (retry), pois o comando
 * pode ainda ser válido sobre o estado mais novo.</p>
 *
 * <p>É o equivalente "sem lock" do controle de versão: em vez de travar a linha,
 * deixamos os dois prosseguirem e detectamos o conflito no commit — melhor
 * throughput quando conflitos são raros.</p>
 */
public class ConcurrencyConflictException extends RuntimeException {

    public ConcurrencyConflictException(String aggregateId, long expectedVersion) {
        super("Conflito de concorrência no agregado %s: versão esperada %d não é mais a atual"
                .formatted(aggregateId, expectedVersion));
    }
}

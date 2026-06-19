package com.study.ecommerce.buildingblocks.cqrs;

/**
 * Handler de um {@link Command}.
 *
 * <p>Orquestra o caso de uso de escrita: carrega o agregado, invoca o método de
 * negócio (que valida invariantes e gera eventos) e persiste. Idealmente fino —
 * a REGRA mora no agregado, não aqui.</p>
 *
 * @param <C> tipo do command
 * @param <R> tipo do retorno (frequentemente o id criado, ou {@link Void})
 */
public interface CommandHandler<C extends Command, R> {
    R handle(C command);
}

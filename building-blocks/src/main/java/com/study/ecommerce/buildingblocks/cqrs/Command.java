package com.study.ecommerce.buildingblocks.cqrs;

/**
 * Marcador para um COMMAND (lado de ESCRITA do CQRS).
 *
 * <p>Um command expressa uma <b>intenção</b> de alterar o estado: "faça X".
 * Nome no imperativo: {@code PlaceOrder}, {@code ConfirmOrder}. Pode ser <b>recusado</b>
 * (ao contrário de um evento, que é um fato consumado). Não retorna dados de leitura;
 * no máximo, o id do que foi criado e o sucesso/falha da operação.</p>
 */
public interface Command {
}

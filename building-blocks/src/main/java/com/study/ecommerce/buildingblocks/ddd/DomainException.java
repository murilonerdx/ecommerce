package com.study.ecommerce.buildingblocks.ddd;

/**
 * Exceção lançada quando uma INVARIANTE de negócio é violada.
 *
 * <p>É deliberadamente distinta de erros técnicos (NPE, timeout de rede). Uma
 * {@code DomainException} significa "a operação é inválida segundo as regras do
 * negócio" — ex.: confirmar um pedido já cancelado, ou criar um pedido sem itens.
 * Os adapters web traduzem isto para um HTTP 409/422, não um 500.</p>
 */
public class DomainException extends RuntimeException {

    public DomainException(String message) {
        super(message);
    }
}

package com.study.ecommerce.buildingblocks.ddd;

import java.util.ArrayList;
import java.util.List;

/**
 * Raiz de Agregado (DDD) com suporte a EVENT SOURCING.
 *
 * <p>Um <b>agregado</b> é o limite de consistência transacional: um conjunto de
 * objetos que mudam juntos e respeitam INVARIANTES de negócio. A <b>raiz</b> é o
 * único ponto de entrada — ninguém altera o interior do agregado por fora.</p>
 *
 * <p>Diferença crucial em relação a um modelo "anêmico/CRUD":</p>
 * <ul>
 *   <li>Métodos de negócio NÃO mexem direto nos campos. Eles <b>decidem</b> e, se
 *       a regra permite, chamam {@link #causes(DomainEvent)} para registrar um
 *       evento.</li>
 *   <li>É o método {@link #apply(DomainEvent)} que efetivamente MUTA o estado —
 *       e ele é chamado tanto ao criar um evento novo quanto ao reconstruir o
 *       agregado a partir do histórico ({@link #replay(List)}).</li>
 * </ul>
 *
 * <p>Isso garante que "criar evento" e "reconstruir do zero" produzam exatamente o
 * mesmo estado — a propriedade que torna o Event Sourcing confiável.</p>
 *
 * @param <ID> tipo do identificador do agregado (um Value Object, ex.: OrderId)
 */
public abstract class AggregateRoot<ID> {

    /** Eventos novos ainda não persistidos (o "delta" desta unidade de trabalho). */
    private final List<DomainEvent> changes = new ArrayList<>();

    /**
     * Versão JÁ PERSISTIDA do agregado = número do último evento gravado no stream.
     * É a base da CONCORRÊNCIA OTIMISTA: ao salvar, exigimos que o store ainda
     * esteja nesta versão; se outro escritor avançou, o append falha.
     */
    private long version = 0;

    /** Identidade do agregado. */
    public abstract ID id();

    /**
     * Aplica um evento ao estado interno. DEVE ser uma função pura de mutação:
     * sem I/O, sem validação, sem efeitos colaterais — apenas "como este fato muda
     * meus campos". É chamado no replay e ao registrar eventos novos.
     */
    protected abstract void apply(DomainEvent event);

    /**
     * Registra um fato novo: aplica-o ao estado E o adiciona ao delta a persistir.
     * Use isto nos métodos de negócio APÓS validar as invariantes.
     */
    protected void causes(DomainEvent event) {
        apply(event);
        changes.add(event);
    }

    /**
     * Reconstrói o estado reproduzindo o histórico de eventos (o "fold").
     * Cada evento aplicado incrementa a versão persistida.
     */
    public final void replay(List<? extends DomainEvent> history) {
        for (DomainEvent event : history) {
            apply(event);
            version++;
        }
    }

    /** Eventos pendentes de persistência (imutável). */
    public final List<DomainEvent> changes() {
        return List.copyOf(changes);
    }

    public final boolean hasChanges() {
        return !changes.isEmpty();
    }

    /**
     * Chamado pelo repositório APÓS gravar com sucesso: promove o delta a "versão
     * oficial" e limpa o buffer de mudanças.
     */
    public final void markChangesAsCommitted() {
        version += changes.size();
        changes.clear();
    }

    /** Versão persistida (último sequence_no gravado). */
    public final long version() {
        return version;
    }
}

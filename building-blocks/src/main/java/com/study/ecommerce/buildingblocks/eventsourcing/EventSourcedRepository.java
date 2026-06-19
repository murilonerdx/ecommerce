package com.study.ecommerce.buildingblocks.eventsourcing;

import com.study.ecommerce.buildingblocks.ddd.AggregateRoot;
import com.study.ecommerce.buildingblocks.ddd.DomainEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Base genérica para repositórios de agregados <b>event-sourced</b>.
 *
 * <p>Encapsula o ciclo de vida fundamental:</p>
 * <ol>
 *   <li><b>load</b>: lê o stream do {@link EventStore}, desserializa cada
 *       {@link StoredEvent} em {@link DomainEvent} e faz o agregado se reconstruir
 *       via {@code replay} (o "fold" dos eventos).</li>
 *   <li><b>save</b>: pega o delta de eventos novos do agregado, calcula seus
 *       {@code sequenceNo} a partir da versão lida e os anexa com concorrência
 *       otimista (a versão lida vira o {@code expectedVersion}).</li>
 * </ol>
 *
 * <p>Subclasses concretas (ex.: {@code OrderRepository}) só precisam dizer COMO
 * criar um agregado vazio e qual o nome do tipo.</p>
 *
 * @param <A>  tipo do agregado
 * @param <ID> tipo do id do agregado
 */
public abstract class EventSourcedRepository<A extends AggregateRoot<ID>, ID> {

    protected final EventStore eventStore;
    protected final EventSerializer serializer;

    protected EventSourcedRepository(EventStore eventStore, EventSerializer serializer) {
        this.eventStore = eventStore;
        this.serializer = serializer;
    }

    /** Cria uma instância "vazia" pronta para receber {@code replay}. */
    protected abstract A createEmpty();

    /** Nome lógico do tipo do agregado (ex.: "Order"). */
    protected abstract String aggregateType();

    /** Converte o id tipado para a String usada como chave do stream. */
    protected String streamId(ID id) {
        return id.toString();
    }

    /** Reconstrói o agregado a partir de seu histórico de eventos. */
    public Optional<A> load(ID id) {
        List<StoredEvent> stream = eventStore.readStream(streamId(id));
        if (stream.isEmpty()) {
            return Optional.empty();
        }
        A aggregate = createEmpty();
        List<DomainEvent> history = new ArrayList<>(stream.size());
        for (StoredEvent stored : stream) {
            history.add(serializer.deserialize(stored));
        }
        aggregate.replay(history);
        return Optional.of(aggregate);
    }

    /** Persiste os eventos novos do agregado (no-op se não houver mudanças). */
    public void save(A aggregate) {
        List<DomainEvent> changes = aggregate.changes();
        if (changes.isEmpty()) {
            return;
        }
        long expectedVersion = aggregate.version();
        String stream = streamId(aggregate.id());

        List<StoredEvent> toAppend = new ArrayList<>(changes.size());
        long seq = expectedVersion;
        for (DomainEvent event : changes) {
            seq++; // primeiro evento novo = expectedVersion + 1
            toAppend.add(serializer.serialize(stream, aggregateType(), seq, event));
        }

        eventStore.appendToStream(stream, aggregateType(), expectedVersion, toAppend);
        aggregate.markChangesAsCommitted();
    }
}

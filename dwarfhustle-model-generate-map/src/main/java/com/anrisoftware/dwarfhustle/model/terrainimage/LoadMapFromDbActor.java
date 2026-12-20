/*
 * dwarfhustle-model-generate-map - Manages the compile dependencies for the model.
 * Copyright © 2022-2025 Erwin Müller (erwin.mueller@anrisoftware.com)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package com.anrisoftware.dwarfhustle.model.terrainimage;

import static com.anrisoftware.dwarfhustle.model.actor.CreateActorMessage.createNamedActor;
import static com.anrisoftware.dwarfhustle.model.api.objects.GameMap.getGameMap;
import static com.anrisoftware.dwarfhustle.model.api.objects.WorldMap.getWorldMap;
import static java.util.concurrent.TimeUnit.SECONDS;

import java.time.Duration;
import java.util.concurrent.CompletionStage;

import org.lable.oss.uniqueid.IDGenerator;

import com.anrisoftware.dwarfhustle.model.actor.ActorSystemProvider;
import com.anrisoftware.dwarfhustle.model.actor.MessageActor.Message;
import com.anrisoftware.dwarfhustle.model.actor.ShutdownMessage;
import com.anrisoftware.dwarfhustle.model.api.objects.GameMap;
import com.anrisoftware.dwarfhustle.model.api.objects.IdsObjectsProvider.IdsObjects;
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsGetter;
import com.anrisoftware.dwarfhustle.model.db.cache.AbstractJcsCacheActor;
import com.anrisoftware.dwarfhustle.model.terrainimage.ImportImageMessage.ImportImageErrorMessage;
import com.google.inject.Injector;
import com.google.inject.assistedinject.Assisted;

import akka.actor.typed.ActorRef;
import akka.actor.typed.Behavior;
import akka.actor.typed.javadsl.ActorContext;
import akka.actor.typed.javadsl.BehaviorBuilder;
import akka.actor.typed.javadsl.Behaviors;
import akka.actor.typed.receptionist.ServiceKey;
import jakarta.inject.Inject;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;

/**
 * Loads the {@link GameMap} from a database.
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@Slf4j
public class LoadMapFromDbActor {

    public static final ServiceKey<Message> KEY = ServiceKey.create(Message.class,
            LoadMapFromDbActor.class.getSimpleName());

    public static final String NAME = LoadMapFromDbActor.class.getSimpleName();

    public static final int ID = KEY.hashCode();

    /**
     * Factory to create {@link AbstractJcsCacheActor}.
     *
     * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
     */
    public interface LoadMapFromDbActorFactory {

        LoadMapFromDbActor create(ActorContext<Message> context, ObjectsGetter og);
    }

    public static Behavior<Message> create(Injector injector, ActorSystemProvider actor,
            LoadMapFromDbActorFactory actorFactory, CompletionStage<ObjectsGetter> og) {
        return Behaviors.setup(
                context -> actorFactory.create(context, og.toCompletableFuture().get(15, SECONDS)).start(injector));
    }

    /**
     * Creates the {@link LoadMapFromDbActor}.
     *
     * @param injector the {@link Injector} injector.
     * @param timeout  the {@link Duration} timeout.
     */
    public static CompletionStage<ActorRef<Message>> create(Injector injector, Duration timeout,
            CompletionStage<ObjectsGetter> og) {
        final var actor = injector.getInstance(ActorSystemProvider.class);
        final var actorFactory = injector.getInstance(LoadMapFromDbActorFactory.class);
        return createNamedActor(actor.getActorSystem(), timeout, ID, KEY, NAME,
                create(injector, actor, actorFactory, og));
    }

    @Inject
    @Assisted
    private ActorContext<Message> context;

    @Inject
    @Assisted
    private ObjectsGetter og;

    @Inject
    @IdsObjects
    private IDGenerator gen;

    /**
     * @see #getInitialBehavior()
     */
    public Behavior<Message> start(Injector injector) {
        return getInitialBehavior().build();
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private Behavior<Message> onLoadGameMap(LoadGameMapMessage m) {
        log.debug("onImportImage {}", m);
        try {
            loadGameMap(m);
        } catch (final Exception e) {
            log.error("onImportImage", e);
            m.replyTo.tell(new ImportImageErrorMessage(e));
            return Behaviors.stopped();
        }
        return Behaviors.same();
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    @SneakyThrows
    private void loadGameMap(LoadGameMapMessage m) {
        var wm = getWorldMap(og, 0).orElseThrow();
        var gm = getGameMap(og, wm.getCurrentMap()).orElseThrow();
        m.replyTo.tell(new LoadGameMapMessage.LoadGameMapSuccessMessage(wm, gm));
    }

    /**
     * <ul>
     * <li>
     * </ul>
     */
    private Behavior<Message> onShutdown(ShutdownMessage m) {
        log.debug("onShutdown {}", m);
        return Behaviors.stopped();
    }

    /**
     * Returns the behaviors after the actor was initialized. Returns a behavior for
     * the messages:
     *
     * <ul>
     * <li>{@link LoadGameMapMessage}
     * <li>{@link ShutdownMessage}
     * </ul>
     */
    private BehaviorBuilder<Message> getInitialBehavior() {
        return Behaviors.receive(Message.class)//
                .onMessage(LoadGameMapMessage.class, this::onLoadGameMap)//
                .onMessage(ShutdownMessage.class, this::onShutdown)//
        ;
    }
}

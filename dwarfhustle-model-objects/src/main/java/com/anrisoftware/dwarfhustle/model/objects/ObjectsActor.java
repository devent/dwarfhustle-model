/*
 * dwarfhustle-model-objects - Manages the compile dependencies for the model.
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
package com.anrisoftware.dwarfhustle.model.objects;

import static com.anrisoftware.dwarfhustle.model.actor.CreateActorMessage.createNamedActor;
import static com.anrisoftware.dwarfhustle.model.api.objects.GameMap.getGameMap;
import static com.anrisoftware.dwarfhustle.model.api.objects.GameMapObject.getGameMapObject;
import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlockObjects.getMapBlockObjects;
import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlockObjects.setMapBlockObjects;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.MutableList;
import org.lable.oss.uniqueid.IDGenerator;

import com.anrisoftware.dwarfhustle.model.actor.ActorSystemProvider;
import com.anrisoftware.dwarfhustle.model.actor.MessageActor.Message;
import com.anrisoftware.dwarfhustle.model.actor.ShutdownMessage;
import com.anrisoftware.dwarfhustle.model.api.objects.GameMapObject;
import com.anrisoftware.dwarfhustle.model.api.objects.GameObject;
import com.anrisoftware.dwarfhustle.model.api.objects.IdsObjectsProvider.IdsObjects;
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsGetter;
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsSetter;
import com.anrisoftware.dwarfhustle.model.api.objects.PlaceHolderGameMapObject;
import com.anrisoftware.dwarfhustle.model.db.cache.CacheResponseMessage;
import com.anrisoftware.dwarfhustle.model.db.cache.MapObjectsJcsCacheActor;
import com.anrisoftware.dwarfhustle.model.db.cache.StoredObjectsJcsCacheActor;
import com.anrisoftware.dwarfhustle.model.objects.DeleteBulkObjectsMessage.DeleteBulkObjectsErrorMessage;
import com.anrisoftware.dwarfhustle.model.objects.DeleteBulkObjectsMessage.DeleteBulkObjectsSuccessMessage;
import com.anrisoftware.dwarfhustle.model.objects.DeleteObjectMessage.DeleteObjectErrorMessage;
import com.anrisoftware.dwarfhustle.model.objects.DeleteObjectMessage.DeleteObjectSuccessMessage;
import com.anrisoftware.dwarfhustle.model.objects.InsertObjectMessage.InsertObjectErrorMessage;
import com.anrisoftware.dwarfhustle.model.objects.InsertObjectMessage.InsertObjectSuccessMessage;
import com.anrisoftware.dwarfhustle.model.objects.RetrieveObjectsMessage.RetrieveObjectsErrorMessage;
import com.anrisoftware.dwarfhustle.model.objects.RetrieveObjectsMessage.RetrieveObjectsSuccessMessage;
import com.google.inject.Injector;
import com.google.inject.assistedinject.Assisted;

import akka.actor.typed.ActorRef;
import akka.actor.typed.Behavior;
import akka.actor.typed.javadsl.ActorContext;
import akka.actor.typed.javadsl.BehaviorBuilder;
import akka.actor.typed.javadsl.Behaviors;
import akka.actor.typed.javadsl.StashBuffer;
import akka.actor.typed.receptionist.ServiceKey;
import jakarta.inject.Inject;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.ToString;
import lombok.val;
import lombok.extern.slf4j.Slf4j;

/**
 * Actor that instanciates {@link GameObject}s
 *
 * @see InsertObjectMessage
 * @see DeleteObjectMessage
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@Slf4j
public class ObjectsActor {

    public static final ServiceKey<Message> KEY = ServiceKey.create(Message.class, ObjectsActor.class.getSimpleName());

    public static final String NAME = ObjectsActor.class.getSimpleName();

    public static final int ID = KEY.hashCode();

    @RequiredArgsConstructor
    @ToString(callSuper = true)
    private static class InitialStateMessage extends Message {
        public final ObjectsGetter og;
        public final ObjectsSetter os;
        public final ObjectsGetter mg;
        public final ObjectsSetter ms;
    }

    @RequiredArgsConstructor
    @ToString(callSuper = true)
    private static class SetupErrorMessage extends Message {
        public final Throwable cause;
    }

    @RequiredArgsConstructor
    @ToString(callSuper = true)
    private static class WrappedCacheResponse extends Message {
        public final CacheResponseMessage<?> res;
    }

    /**
     * Factory to create {@link ObjectsActor}.
     *
     * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
     */
    public interface ObjectsActorFactory {
        ObjectsActor create(ActorContext<Message> context, StashBuffer<Message> stash);
    }

    /**
     * Creates the {@link ObjectsActor}.
     */
    private static Behavior<Message> create(Injector injector, ActorSystemProvider actor) {
        return Behaviors.withStash(100, stash -> Behaviors.setup(context -> {
            context.pipeToSelf(CompletableFuture.supplyAsync(() -> returnInitialState(injector, actor)),
                    (result, cause) -> {
                        if (cause == null) {
                            return result;
                        } else {
                            log.error("Create error", cause);
                            return new SetupErrorMessage(cause);
                        }
                    });
            return injector.getInstance(ObjectsActorFactory.class).create(context, stash).start(injector);
        }));
    }

    /**
     * Creates the {@link ObjectsActor}.
     */
    public static CompletionStage<ActorRef<Message>> create(Injector injector, Duration timeout) {
        final var actor = injector.getInstance(ActorSystemProvider.class);
        return createNamedActor(actor.getActorSystem(), timeout, ID, KEY, NAME, create(injector, actor));
    }

    private static Message returnInitialState(Injector injector, ActorSystemProvider actor) {
        try {
            final var og = actor.getObjectGetterAsyncNow(StoredObjectsJcsCacheActor.ID);
            final var os = actor.getObjectSetterAsyncNow(StoredObjectsJcsCacheActor.ID);
            final var mg = actor.getObjectGetterAsyncNow(MapObjectsJcsCacheActor.ID);
            final var ms = actor.getObjectSetterAsyncNow(MapObjectsJcsCacheActor.ID);
            return new InitialStateMessage(og, os, mg, ms);
        } catch (final Exception ex) {
            throw ex;
        }
    }

    @Inject
    @Assisted
    private ActorContext<Message> context;

    @Inject
    @Assisted
    private StashBuffer<Message> buffer;

    @Inject
    @IdsObjects
    private IDGenerator ids;

    private InitialStateMessage is;

    /**
     * Stash behavior. Returns a behavior for the messages:
     *
     * <ul>
     * <li>{@link InitialStateMessage}
     * <li>{@link SetupErrorMessage}
     * <li>{@link Message}
     * </ul>
     */
    @SneakyThrows
    public Behavior<Message> start(Injector injector) {
        return Behaviors.receive(Message.class)//
                .onMessage(InitialStateMessage.class, this::onInitialState)//
                .onMessage(SetupErrorMessage.class, this::onSetupError)//
                .onMessage(Message.class, this::stashOtherCommand)//
                .build();
    }

    private Behavior<Message> stashOtherCommand(Message m) {
        log.debug("stashOtherCommand: {}", m);
        buffer.stash(m);
        return Behaviors.same();
    }

    private Behavior<Message> onSetupError(SetupErrorMessage m) {
        log.debug("onSetupError: {}", m);
        return Behaviors.stopped();
    }

    /**
     * Returns a behavior for the messages from {@link #getInitialBehavior()}
     */
    private Behavior<Message> onInitialState(InitialStateMessage m) {
        log.debug("onInitialState");
        is = m;
        return buffer.unstashAll(getInitialBehavior()//
                .build());
    }

    /**
     * @see ShutdownMessage
     */
    private Behavior<Message> onShutdown(ShutdownMessage m) {
        log.debug("onShutdown {}", m);
        return Behaviors.stopped();
    }

    /**
     * @see InsertObjectMessage
     */
    @SneakyThrows
    private Behavior<Message> onInsertObject(InsertObjectMessage<? super ObjectResponseMessage> m) {
        try {
            final GameMapObject go = m.ko.createObject(ids.generate());
            go.setMap(m.gm);
            go.setPos(m.pos);
            go.setVisible(true);
            go.setCanSelect(true);
            m.setup.accept(go);
            is.os.set(go.getObjectType(), go);
            final var gm = getGameMap(is.og, m.gm).orElseThrow();
            final var mo = getMapBlockObjects(is.mg, gm, go.getPos()).orElseThrow();
            mo.addObject(go);
            is.os.set(gm.getObjectType(), gm);
            setMapBlockObjects(is.ms, mo);
            m.onInserted.run();
            m.replyTo.tell(new InsertObjectSuccessMessage(go));
        } catch (Exception e) {
            m.replyTo.tell(new InsertObjectErrorMessage(m, e));
        }
        return Behaviors.same();
    }

    /**
     * @see DeleteObjectSuccessMessage
     */
    @SneakyThrows
    private Behavior<Message> onDeleteObject(DeleteObjectMessage<? super ObjectResponseMessage> m) {
        try {
            final var go = getGameMapObject(is.og, m.type, m.id).orElseThrow();
            final val gm = getGameMap(is.og, m.gm).orElseThrow();
            final var mo = getMapBlockObjects(is.mg, gm, go.getPos()).orElseThrow();
            mo.removeObject(go);
            is.os.remove(go.getObjectType(), go);
            is.os.set(gm.getObjectType(), gm);
            setMapBlockObjects(is.ms, mo);
            m.onDeleted.run();
            m.replyTo.tell(new DeleteObjectSuccessMessage());
        } catch (

        Exception e) {
            m.replyTo.tell(new DeleteObjectErrorMessage(m, e));
        }
        return Behaviors.same();
    }

    /**
     * @see DeleteBulkObjectsMessage
     */
    @SneakyThrows
    private Behavior<Message> onDeleteBulkObjectsMessage(DeleteBulkObjectsMessage<? super ObjectResponseMessage> m) {
        try {
            final val gm = getGameMap(is.og, m.gm).orElseThrow();
            for (var it = m.ids.longIterator(); it.hasNext();) {
                final long id = it.next();
                final var go = getGameMapObject(is.og, m.type, id).orElseThrow();
                final var mo = getMapBlockObjects(is.mg, gm, go.getPos()).orElseThrow();
                mo.removeObject(go);
                is.os.remove(go.getObjectType(), go);
                is.os.set(gm.getObjectType(), gm);
                setMapBlockObjects(is.ms, mo);
            }
            m.onDeleted.run();
            m.replyTo.tell(new DeleteBulkObjectsSuccessMessage());
        } catch (

        Exception e) {
            m.replyTo.tell(new DeleteBulkObjectsErrorMessage(m, e));
        }
        return Behaviors.same();
    }

    /**
     * @see RetrieveObjectsMessage
     */
    @SneakyThrows
    private Behavior<Message> onRetrieveObjects(RetrieveObjectsMessage<? super ObjectResponseMessage> m) {
        try {
            final val gm = getGameMap(is.og, m.gm).orElseThrow();
            MutableList<GameMapObject> objects = Lists.mutable.empty();
            final val mo = getMapBlockObjects(is.mg, gm, m.pos.getX(), m.pos.getY(), m.pos.getZ()).orElseThrow();
            mo.getOids().forEachKeyValue((id, type) -> {
                final var go = getGameMapObject(is.og, type, id).orElse(PlaceHolderGameMapObject.INSTANCE);
                objects.add(go);
            });
            m.consumer.accept(objects);
            m.replyTo.tell(new RetrieveObjectsSuccessMessage(objects));
        } catch (Exception e) {
            m.replyTo.tell(new RetrieveObjectsErrorMessage(m, e));
        }
        return Behaviors.same();
    }

    /**
     * Returns a behavior for the messages:
     *
     * <ul>
     * <li>{@link ShutdownMessage}
     * </ul>
     */
    private BehaviorBuilder<Message> getInitialBehavior() {
        return Behaviors.receive(Message.class)//
                .onMessage(ShutdownMessage.class, this::onShutdown)//
                .onMessage(InsertObjectMessage.class, this::onInsertObject)//
                .onMessage(DeleteObjectMessage.class, this::onDeleteObject)//
                .onMessage(DeleteBulkObjectsMessage.class, this::onDeleteBulkObjectsMessage)//
                .onMessage(RetrieveObjectsMessage.class, this::onRetrieveObjects)//
        ;
    }

}

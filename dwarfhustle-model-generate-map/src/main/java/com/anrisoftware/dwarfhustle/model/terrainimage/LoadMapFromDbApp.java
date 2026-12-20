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

import static com.anrisoftware.dwarfhustle.model.api.objects.GameMap.getGameMap;
import static com.anrisoftware.dwarfhustle.model.api.objects.WorldMap.getWorldMap;
import static com.anrisoftware.dwarfhustle.model.terrainimage.LoadGameMapMessage.askLoadGameMap;
import static java.time.Duration.ofSeconds;
import static java.util.concurrent.CompletableFuture.supplyAsync;
import static org.apache.commons.io.filefilter.FileFilterUtils.and;
import static org.apache.commons.io.filefilter.FileFilterUtils.directoryFileFilter;
import static org.apache.commons.io.filefilter.FileFilterUtils.prefixFileFilter;

import java.io.File;
import java.io.FileFilter;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;

import org.lable.oss.uniqueid.IDGenerator;

import com.anrisoftware.dwarfhustle.model.actor.ActorSystemProvider;
import com.anrisoftware.dwarfhustle.model.actor.MessageActor.Message;
import com.anrisoftware.dwarfhustle.model.actor.ShutdownMessage;
import com.anrisoftware.dwarfhustle.model.api.objects.GameMap;
import com.anrisoftware.dwarfhustle.model.api.objects.IdsObjectsProvider.IdsObjects;
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsGetter;
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsSetter;
import com.anrisoftware.dwarfhustle.model.api.objects.WorldMap;
import com.anrisoftware.dwarfhustle.model.db.cache.MapObjectsJcsCacheActor;
import com.anrisoftware.dwarfhustle.model.db.cache.StoredObjectsJcsCacheActor;
import com.anrisoftware.dwarfhustle.model.db.cache.StringObjectsJcsCacheActor;
import com.anrisoftware.dwarfhustle.model.db.rocksdb.RocksDbObjectsStore;
import com.anrisoftware.dwarfhustle.model.db.rocksdb.RocksDbObjectsStore.RocksDbObjectsStoreFactory;
import com.anrisoftware.dwarfhustle.model.db.strings.StringsLuceneStorage;
import com.anrisoftware.dwarfhustle.model.db.strings.StringsLuceneStorage.StringsLuceneStorageFactory;
import com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.KnowledgeJcsCacheActor;
import com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.PowerLoomKnowledgeActor;
import com.anrisoftware.dwarfhustle.model.objects.ObjectsActor;
import com.anrisoftware.dwarfhustle.model.terrainimage.LoadGameMapMessage.LoadGameMapErrorMessage;
import com.anrisoftware.dwarfhustle.model.terrainimage.LoadGameMapMessage.LoadGameMapSuccessMessage;
import com.google.inject.AbstractModule;
import com.google.inject.Injector;

import akka.Done;
import akka.actor.typed.ActorRef;
import jakarta.inject.Inject;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;

/**
 * Imports a map from an image file to the database.
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@Slf4j
public class LoadMapFromDbApp {

    private static final Duration LOAD_TIMEOUT = Duration.ofMinutes(20);

    @Inject
    private ActorSystemProvider actor;

    @Inject
    @IdsObjects
    private IDGenerator gen;

    @Inject
    private RocksDbObjectsStoreFactory goStorageFactory;

    @Inject
    private StringsLuceneStorageFactory soStorageFactory;

    private ActorRef<Message> loadActor;

    private ActorRef<Message> cacheActor;

    private RocksDbObjectsStore goStorage;

    private Map<Long, RocksDbObjectsStore> gmStorages;

    private StringsLuceneStorage soStorage;

    private WorldMap wm;

    private GameMap gm;

    /**
     * Initiate the importer.
     *
     * @param injector the {@link Injector} with external modules.
     */
    public CompletableFuture<Void> init(Injector injector, File root) {
        initStorage(root);
        var childInjector = injector.createChildInjector(new AbstractModule() {
            @Override
            protected void configure() {
            }

        });
        return CompletableFuture.allOf( //
                createObjectsCacheStage(injector).thenAccept(a -> {
                    this.cacheActor = a;
                    createKnowledgeWait(injector);
                    createObjectsWait(injector);
                    createMapObjectsCacheWait(injector);
                }).toCompletableFuture(), //
                createStringsCacheStage(injector).thenAccept(a -> {
                }).toCompletableFuture(),
                //
                createLoadActor(childInjector).toCompletableFuture()). //
                toCompletableFuture().exceptionally(this::errorInit);
    }

    @SneakyThrows
    private void createObjectsWait(Injector injector) {
        ObjectsActor.create(injector, ofSeconds(1)).whenComplete((cache, ex) -> {
            if (ex != null) {
                log.error("ObjectsActor", ex);
            }
        }).toCompletableFuture().get();
    }

    @SneakyThrows
    private void createKnowledgeWait(Injector injector) {
        createKnowledgeCache(injector, actor).thenAccept((aa) -> {
            createPowerLoomWait(injector);
        }).toCompletableFuture().get();
    }

    @SneakyThrows
    private void createPowerLoomWait(Injector injector) {
        createPowerLoom(injector, actor).toCompletableFuture().get();
    }

    private CompletionStage<ActorRef<Message>> createStringsCacheStage(Injector injector) {
        return createStringsCache(injector, supplyAsync(() -> soStorage), supplyAsync(() -> soStorage));
    }

    private static CompletionStage<ActorRef<Message>> createStringsCache(Injector injector,
            CompletionStage<ObjectsGetter> og, CompletionStage<ObjectsSetter> os) {
        var task = StringObjectsJcsCacheActor.create(injector, ofSeconds(1), og, os);
        return task.whenComplete((ret, ex) -> {
            if (ex != null) {
                log.error("Error create cache " + StringObjectsJcsCacheActor.ID, ex);
            } else {
                log.debug("Cache created " + StringObjectsJcsCacheActor.ID);
            }
        });
    }

    private CompletionStage<ActorRef<Message>> createMapObjectsCacheWait(Injector injector) {
        var storage = gmStorages.get(gm.getId());
        Objects.requireNonNull(storage);
        return createMapObjectsCache(injector, supplyAsync(() -> storage), supplyAsync(() -> storage));
    }

    private static CompletionStage<ActorRef<Message>> createMapObjectsCache(Injector injector,
            CompletionStage<ObjectsGetter> og, CompletionStage<ObjectsSetter> os) {
        var task = MapObjectsJcsCacheActor.create(injector, ofSeconds(1), og, os);
        return task.whenComplete((ret, ex) -> {
            if (ex != null) {
                log.error("Error create cache " + MapObjectsJcsCacheActor.ID, ex);
            } else {
                log.debug("Cache created " + MapObjectsJcsCacheActor.ID);
            }
        });
    }

    private CompletionStage<ActorRef<Message>> createObjectsCacheStage(Injector injector) {
        return createObjectsCache(injector, supplyAsync(() -> goStorage), supplyAsync(() -> goStorage));
    }

    private static CompletionStage<ActorRef<Message>> createObjectsCache(Injector injector,
            CompletionStage<ObjectsGetter> og, CompletionStage<ObjectsSetter> os) {
        var task = StoredObjectsJcsCacheActor.create(injector, Duration.ofSeconds(30), og, os);
        return task.whenComplete((ret, ex) -> {
            if (ex != null) {
                log.error("Error create cache " + StoredObjectsJcsCacheActor.ID, ex);
            } else {
                log.debug("Cache created " + StoredObjectsJcsCacheActor.ID);
            }
        });
    }

    private static CompletionStage<ActorRef<Message>> createPowerLoom(Injector injector, ActorSystemProvider actor) {
        return PowerLoomKnowledgeActor.create(injector, ofSeconds(1), actor.getActorAsync(KnowledgeJcsCacheActor.ID),
                actor.getObjectGetterAsync(KnowledgeJcsCacheActor.ID)).whenComplete((ret, ex) -> {
                    if (ex != null) {
                        log.error("Error create cache " + PowerLoomKnowledgeActor.ID, ex);
                    } else {
                        log.debug("Cache created " + PowerLoomKnowledgeActor.ID);
                    }
                });
    }

    private static CompletionStage<ActorRef<Message>> createKnowledgeCache(Injector injector,
            ActorSystemProvider actor) {
        return KnowledgeJcsCacheActor.create(injector, ofSeconds(10)).whenComplete((ret, ex) -> {
            if (ex != null) {
                log.error("Error create cache " + KnowledgeJcsCacheActor.ID, ex);
            } else {
                log.debug("Cache created " + KnowledgeJcsCacheActor.ID);
            }
        });
    }

    /**
     * Init storages.
     */
    private void initStorage(File root) {
        var gameObjectsPath = new File(root, "objects");
        if (!gameObjectsPath.isDirectory()) {
            gameObjectsPath.mkdir();
        }
        this.gmStorages = new HashMap<>();
        for (var mapdir : root.listFiles((FileFilter) and(directoryFileFilter(), prefixFileFilter("map-")))) {
            loadGameMap(mapdir);
        }
        var stringsPath = new File(root, "strings");
        if (!stringsPath.isDirectory()) {
            stringsPath.mkdir();
        }
        this.soStorage = soStorageFactory.create(stringsPath.toPath());
        this.goStorage = goStorageFactory.create(gameObjectsPath.toPath());
        this.wm = getWorldMap(goStorage, 0).orElseThrow();
        this.gm = getGameMap(goStorage, wm.getCurrentMap()).orElseThrow();
    }

    private void loadGameMap(File mapdir) {
        var storage = goStorageFactory.create(mapdir.toPath());
        long mapId = Long.parseLong(mapdir.getName().substring("map-".length()));
        this.gmStorages.put(mapId, storage);
    }

    private CompletionStage<ActorRef<Message>> createLoadActor(Injector injector) {
        return LoadMapFromDbActor
                .create(injector, ofSeconds(1), actor.getObjectGetterAsync(StoredObjectsJcsCacheActor.ID))
                .whenComplete((ret, ex) -> {
                    if (ex != null) {
                        log.error("LoadMapFromDbActor.create", ex);
                    } else {
                        this.loadActor = ret;
                        log.debug("LoadMapFromDbActor created");
                    }
                });
    }

    private Void errorInit(Throwable ex) {
        return logError("Init", ex);
    }

    @SneakyThrows
    private Void logError(String msg, Throwable ex) {
        log.error(msg, ex);
        shutdownImporter().toCompletableFuture().get();
        close();
        return null;
    }

    /**
     * Closes the storages.
     */
    @SneakyThrows
    public void close() {
        shutdownImporter().toCompletableFuture().get();
        goStorage.close();
        for (var storage : gmStorages.values()) {
            storage.close();
        }
        soStorage.close();
    }

    /**
     * Shutdowns the importer.
     */
    @SneakyThrows
    public CompletionStage<Done> shutdownImporter() {
        actor.getMainActor().tell(new ShutdownMessage());
        return actor.shutdown();
    }

    /**
     * Starts the import from the image to the database.
     *
     * @param root the {@link File} of the root directory.
     */
    @SuppressWarnings("unused")
    @SneakyThrows
    public void startLoad(File root) {
        var lock = new CountDownLatch(1);
        var ret = askLoadGameMap(loadActor, actor.getScheduler(), LOAD_TIMEOUT, root.getAbsolutePath());
        ret.whenComplete((res, ex) -> {
            if (ex != null) {
                logError("LoadGameMapMessage", ex);
            } else if (res instanceof LoadGameMapSuccessMessage rm) {
                log.info("LoadGameMapMessage Success");
                onLoadSuccess(rm);
            } else if (res instanceof LoadGameMapErrorMessage rm) {
                log.error("LoadGameMapMessage Error", rm.e);
            }
            lock.countDown();
        });
        ret.toCompletableFuture().get();
        lock.await();
    }

    private void onLoadSuccess(LoadGameMapSuccessMessage rm) {
        System.out.println(rm.wm); // TODO
        System.out.println(rm.gm); // TODO
    }

}

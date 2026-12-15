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
package com.anrisoftware.dwarfhustle.model.terrainimage

import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.KnowledgeGetMessage.askKnowledgeObjects
import static java.lang.String.format
import static java.time.Duration.ofSeconds
import static java.util.concurrent.CompletableFuture.supplyAsync
import static org.junit.jupiter.params.provider.Arguments.of

import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.stream.Stream

import org.apache.commons.io.FileUtils
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

import com.anrisoftware.dwarfhustle.model.actor.ActorSystemProvider
import com.anrisoftware.dwarfhustle.model.actor.DwarfhustleModelActorsModule
import com.anrisoftware.dwarfhustle.model.actor.MessageActor.Message
import com.anrisoftware.dwarfhustle.model.api.objects.DwarfhustleModelApiObjectsModule
import com.anrisoftware.dwarfhustle.model.api.objects.GameMap
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsGetter
import com.anrisoftware.dwarfhustle.model.api.objects.WorldMap
import com.anrisoftware.dwarfhustle.model.db.cache.DwarfhustleModelDbCacheModule
import com.anrisoftware.dwarfhustle.model.db.cache.StoredObjectsJcsCacheActor
import com.anrisoftware.dwarfhustle.model.db.rocksdb.RocksDbObjectsStore
import com.anrisoftware.dwarfhustle.model.knowledge.evrete.TerrainKnowledge
import com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges
import com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DwarfhustleModelKnowledgePowerloomPlModule
import com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.KnowledgeJcsCacheActor
import com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.PowerLoomKnowledgeActor
import com.anrisoftware.dwarfhustle.model.terrainimage.TerrainImageCreateMap.TerrainImageCreateMapFactory
import com.google.inject.AbstractModule
import com.google.inject.Guice
import com.google.inject.Injector
import com.google.inject.assistedinject.FactoryModuleBuilder

import akka.actor.typed.ActorRef

/**
 * @see TerrainImageCreateMap
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
class TerrainImageCreateMapTest {

    static Injector injector

    @TempDir
    static Path tmp

    @BeforeAll
    static void setupActor() {
        injector = Guice.createInjector(
                new DwarfhustleModelActorsModule(),
                new DwarfhustleModelKnowledgePowerloomPlModule(),
                new DwarfhustleModelApiObjectsModule(),
                new DwarfhustleModelDbCacheModule(),
                new AbstractModule() {
                    @Override
                    protected void configure() {
                        install(new FactoryModuleBuilder().implement(TerrainImageCreateMap.class, TerrainImageCreateMap.class)
                                .build(TerrainImageCreateMapFactory.class))
                    }
                }
        )
    }

    @AfterAll
    static void testsFinished() {
        def dest = new File("/home/devent/Projects/dwarf-hustle/terrain-maps/")
        if (System.getProperty("os.name") =~ "^Windows.*") {
            def user = System.getProperty("user.home")
            dest = new File("${user}/Projects/dwarf-hustle/terrain-maps/")
        }
        FileUtils.copyDirectory(tmp.toFile(), dest)
        println "Temp: $tmp Dest: $dest"
    }

    static Stream test_start_import_terrain() {
        def args = []
        //args << of(TerrainImage.terrain_4_4_4_2, true, new Terrain_4_4_4_2_blocks_expected().run())
        //args << of(TerrainImage.terrain_8_8_8_4, true, new Terrain_8_8_8_4_terrain_expected().run())
        //
        //        args << of(TerrainImage.terrain_4_4_4_2, false, new Terrain_4_4_4_2_blocks_expected().run())
        //        args << of(TerrainImage.terrain_8_8_8_4, false, new Terrain_8_8_8_4_blocks_expected().run())
        //args << of(TerrainImage.terrain_32_32_32_4, false, null)
        //args << of(TerrainImage.terrain_32_32_32_8, false, null)
        //args << of(TerrainImage.terrain_512_512_128_16, false, null)
        //args << of(TerrainImage.terrain_512_512_128_32, false, null)
        //args << of(TerrainImage.terrain_512_512_128_64, false, null)
        //
        // took 534 seconds, 8.9 minutes
        args << of(TerrainImage.terrain_128_128_128_8, false, null)
        //        args << of(TerrainImage.terrain_128_128_128_16, false, null)
        //        args << of(TerrainImage.terrain_128_128_128_32, false, null)
        //args << of(TerrainImage.terrain_256_256_128_16, false, null)
        //        args << of(TerrainImage.terrain_256_256_128_32, false, null)
        //        args << of(TerrainImage.terrain_256_256_128_64, false, null)
        Stream.of(args as Object[])
    }

    @ParameterizedTest
    @MethodSource()
    @Timeout(value = 60, unit = TimeUnit.MINUTES)
    void test_start_import_terrain(TerrainImage image, boolean printBlocks, List blocksExpected) {
        def actor = injector.getInstance(ActorSystemProvider.class)
        KnowledgeJcsCacheActor.create(injector, ofSeconds(1)).whenComplete({ cache, ex ->
            if (ex == null) {
                PowerLoomKnowledgeActor.create(
                                injector, ofSeconds(1), supplyAsync({
                                    cache
                                }),
                                supplyAsync({
                                    {
                                        type, key ->
                                    } as ObjectsGetter
                                })).
                        whenComplete({ knowledge, pex ->
                        }).get()
            }
        }).get()
        def terrainKnowledge = new TerrainKnowledge()
        def loaded = new DefaultLoadKnowledges();
        loaded.loadKnowledges({ timeout, type ->
            askKnowledgeObjects(actor.actorSystem, timeout, type)
        })
        terrainKnowledge.setLoadedKnowledges(loaded)
        def terrain = image.terrain
        def gm = new GameMap(1, terrain.width, terrain.height, terrain.depth)
        def worldMap = new WorldMap(1L)
        worldMap.addMap(gm)
        worldMap.setCurrentMap(gm.id)
        def file = format("terrain_%d_%d_%d", gm.width, gm.height, gm.depth)
        def path = Path.of(tmp.toString(), file)
        path.toFile().mkdir()
        def storage = new RocksDbObjectsStore(path)
        ActorRef<Message> cacheActor
        StoredObjectsJcsCacheActor.create(injector, ofSeconds(1), supplyAsync({
            storage
        }), supplyAsync({
            storage
        })).whenComplete({ cache, pex ->
            cacheActor = cache
        }).get()
        def createMap = injector.getInstance(TerrainImageCreateMapFactory).create(
                actor.getObjectGetterAsync(StoredObjectsJcsCacheActor.ID).toCompletableFuture().get(),
                actor.getObjectSetterAsync(StoredObjectsJcsCacheActor.ID).toCompletableFuture().get(),
                terrainKnowledge)
        createMap.startImportMapping(TerrainImageCreateMapTest.class.getResource(image.imageName), terrain, gm)
        storage.set(WorldMap.OBJECT_TYPE, worldMap)
        storage.set(GameMap.OBJECT_TYPE, gm)

        def retrievedWorldMap = storage.get(WorldMap.OBJECT_TYPE, 1L).get()
        def retrievedGameMap = storage.get(GameMap.OBJECT_TYPE, retrievedWorldMap.currentMap).get()
        if (printBlocks) {
            println "["
            for (int z = 0; z <terrain.depth; z++) {
                for (int y = 0; y <terrain.height; y++) {
                    for (int x = 0; x <terrain.width; x++) {
                        def b = retrievedGameMap.getMapBlock(x, y, z)
                        println "[$b.pos.x,$b.pos.y,$b.pos.z,$b.material,$b.object,$b.temp,$b.lux,0b$b.p],"
                    }
                }
            }
            println "]"
        }
        if (blocksExpected) {
            int i = 0
            for (int z = 0; z <terrain.depth; z++) {
                for (int y = 0; y <terrain.height; y++) {
                    for (int x = 0; x <terrain.width; x++) {
                        def b = retrievedGameMap.getMapBlock(x, y, z)
                        assert blocksExpected[i][0] == b.pos.x
                        assert blocksExpected[i][1] == b.pos.y
                        assert blocksExpected[i][2] == b.pos.z
                        assert blocksExpected[i][4] == b.material
                        assert blocksExpected[i][5] == b.object
                        assert blocksExpected[i][6] == b.temp
                        assert blocksExpected[i][7] == b.lux
                        assert blocksExpected[i][8] == b.p.bits
                        i++
                    }
                }
            }
        }
        //        def b = store.findBlock(new GameBlockPos(21, 1, 8)).get().getTwo()
        //        println "[$b.pos.x,$b.pos.y,$b.pos.z,$b.parent,$b.material,$b.object,$b.temp,$b.lux,0b$b.p],"
        //        b = store.findBlock(new GameBlockPos(21, 1, 9)).get().getTwo()
        //        println "[$b.pos.x,$b.pos.y,$b.pos.z,$b.parent,$b.material,$b.object,$b.temp,$b.lux,0b$b.p],"
        storage.close()
        println "$image done"
    }
}

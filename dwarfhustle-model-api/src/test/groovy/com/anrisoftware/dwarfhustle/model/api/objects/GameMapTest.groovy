/*
 * dwarfhustle-model-api - Manages the compile dependencies for the model.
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
package com.anrisoftware.dwarfhustle.model.api.objects

import java.nio.file.Path

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/**
 * @see GameMap
 */
class GameMapTest {

    @Test
    void block_properties_cache_is_bounded_to_64_chunks() {
        def gameMap = new GameMap(1L, 512, 512, 512)
        def chunkOrigins = (0..<65).collect { index ->
            new GameBlockPos((index % 32) * 16, index.intdiv(32) * 16, 0)
        }
        chunkOrigins.each { origin ->
            gameMap.addChunk(new MapChunk(origin))
        }

        chunkOrigins.each { origin ->
            gameMap.getMapBlockProperties(origin.x, origin.y, origin.z)
        }

        assert gameMap.getBlockPropertiesCacheSize() == 64
    }

    @Test
    void line_of_sight_cache_updates_when_transparency_changes_512() {
        def gameMap = new GameMap(1L, 512, 512, 512)
        def chunk = new MapChunk(new GameBlockPos(0, 0, 0))
        gameMap.addChunk(chunk)

        (0..<16).each { z ->
            def block = new MapBlock(new GameBlockPos(2, 3, z))
            block.setProperties(MapBlockFlags.EMPTY.flag)
            chunk.setBlock(2, 3, z, block)
        }
        chunk.setBlock(2, 3, 5, new MapBlock(new GameBlockPos(2, 3, 5)))

        gameMap.prepareLineOfSightCache()
        assert gameMap.getMapBlockProperties(2, 3, 5) == 0
        assert gameMap.getBlockPropertiesCacheSize() == 1
        assert gameMap.isLineOfSightUp(2, 3, 5)
        assert !gameMap.isLineOfSightUp(2, 3, 6)

        def transparentBlock = new MapBlock(new GameBlockPos(2, 3, 5))
        transparentBlock.setProperties(MapBlockFlags.LIQUID.flag)
        gameMap.setMapBlock(2, 3, 5, transparentBlock)

        assert gameMap.isLineOfSightUp(2, 3, 6)
    }

    @Test
    void externalize_game_map_with_person_objects(@TempDir Path dir) {
        def gameMap = new GameMap(1L, 16, 16, 16)
        gameMap.addChunk(new MapChunk(new GameBlockPos(0, 0, 0)))

        def person1 = new Person(101L)
        person1.setMap(gameMap.id)
        person1.setPos(new GameBlockPos(1, 2, 3))
        person1.setFirstName("Ada")
        person1.setLastName("Lovelace")

        def person2 = new Person(102L)
        person2.setMap(gameMap.id)
        person2.setPos(new GameBlockPos(4, 5, 6))
        person2.setFirstName("Alan")
        person2.setLastName("Turing")

        gameMap.addTypeObject(Person.OBJECT_TYPE, person1.id)
        gameMap.addTypeObject(Person.OBJECT_TYPE, person2.id)

        def out = new ByteArrayOutputStream()
        gameMap.writeStream(new DataOutputStream(out))

        def gameMap1 = new GameMap()
        gameMap1.readStream(new DataInputStream(new ByteArrayInputStream(out.toByteArray())))
        assert gameMap1.id == gameMap.id
        assert gameMap1.getChunksCount() == 1
        assert gameMap1.getObjectForType(Person.OBJECT_TYPE).containsAll([person1.id, person2.id])
    }
}

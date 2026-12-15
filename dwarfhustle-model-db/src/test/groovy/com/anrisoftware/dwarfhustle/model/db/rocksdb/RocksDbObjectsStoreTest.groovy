/*
 * dwarfhustle-model-db - Manages the compile dependencies for the model.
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
package com.anrisoftware.dwarfhustle.model.db.rocksdb

import java.nio.file.Path

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

import com.anrisoftware.dwarfhustle.model.api.objects.GameBlockPos
import com.anrisoftware.dwarfhustle.model.api.objects.GameMap
import com.anrisoftware.dwarfhustle.model.api.objects.MapChunk
import com.anrisoftware.dwarfhustle.model.api.objects.Person
import com.anrisoftware.dwarfhustle.model.api.objects.WorldMap

/**
 * @see RocksDbObjectsStore
 */
class RocksDbObjectsStoreTest {

    @Test
    void stores_game_map_with_person_objects(@TempDir Path dir) {
        def worldMap = new WorldMap(1L)

        def gameMap = new GameMap(1L, 16, 16, 16)
        gameMap.addChunk(new MapChunk(new GameBlockPos(0, 0, 0)))

        worldMap.addMap(gameMap)
        worldMap.setCurrentMap(gameMap.id)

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

        new RocksDbObjectsStore(dir).withCloseable { store ->
            store.set(WorldMap.OBJECT_TYPE, worldMap)
            store.set(GameMap.OBJECT_TYPE, gameMap)
            store.set(Person.OBJECT_TYPE, person1)
            store.set(Person.OBJECT_TYPE, person2)

            def restoredWorld = store.get(WorldMap.OBJECT_TYPE, 1L).orElseThrow()
            def restoredMap = store.get(GameMap.OBJECT_TYPE, gameMap.id).orElseThrow()
            def restoredPerson1 = store.get(Person.OBJECT_TYPE, person1.id).orElseThrow()
            def restoredPerson2 = store.get(Person.OBJECT_TYPE, person2.id).orElseThrow()

            assert restoredWorld.id == worldMap.id
            assert restoredWorld.currentMap == worldMap.currentMap
            assert restoredWorld.maps == worldMap.maps
            assert restoredMap.id == gameMap.id
            assert restoredMap.getChunksCount() == 1
            assert restoredMap.getObjectForType(Person.OBJECT_TYPE).containsAll([person1.id, person2.id])
            assert restoredPerson1.map == gameMap.id
            assert restoredPerson1.pos == person1.pos
            assert restoredPerson1.firstName == "Ada"
            assert restoredPerson1.lastName == "Lovelace"
            assert restoredPerson2.map == gameMap.id
            assert restoredPerson2.pos == person2.pos
            assert restoredPerson2.firstName == "Alan"
            assert restoredPerson2.lastName == "Turing"
        }
    }
}

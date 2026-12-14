package com.anrisoftware.dwarfhustle.model.api.objects

import java.nio.file.Path

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/**
 * @see GameMap
 */
class GameMapTest {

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

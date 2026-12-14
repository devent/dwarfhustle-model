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
package com.anrisoftware.dwarfhustle.model.db.fory

import org.apache.fory.Fory
import org.apache.fory.config.Language
import org.junit.jupiter.api.Test

import com.anrisoftware.dwarfhustle.model.api.objects.GameChunkPos

/**
 * @see ForyClassRegistration
 */
class ForyClassRegistrationTest {

    @Test
    void registers_classes_from_classpath_resource() {
        def fory = Fory.builder().withLanguage(Language.JAVA).requireClassRegistration(true).build()
        def pos = new GameChunkPos(1, 2, 3, 4, 5, 6)

        ForyClassRegistration.register(fory)

        assert fory.deserialize(fory.serialize(pos)) == pos
    }
}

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

import org.junit.jupiter.api.Test

/**
 * @see MapChunk
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
class MapChunkTest {

    @Test
    void read_only_activation_reuses_compressed_blocks() {
        def chunk = new MapChunk(new GameBlockPos(0, 0, 0))
        def compressed = chunk.getCompressedBlocks()
        def gameMap = new GameMap(1L, 16, 16, 16)
        gameMap.addChunk(chunk)

        gameMap.activateChunk(0, 0, 0)
        chunk.getBlock(0, 0, 0)
        gameMap.deactivateChunks()

        assert Arrays.equals(chunk.getCompressedBlocks(), compressed)
    }
}

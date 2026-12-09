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
package com.anrisoftware.dwarfhustle.model.api.objects;

import java.io.Serializable;
import java.util.Objects;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

/**
 * Chunk on the game map containing map blocks.
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
/**
 * A 16x16x16 region of map blocks.
 *
 * MapChunk.pos is the world position of this chunk's origin. A missing entry in
 * blocks represents an unallocated/empty block.
 */
@ToString
@Getter
@Setter
public class MapChunk implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final int SIZE_X = 16;

    public static final int SIZE_Y = 16;

    public static final int SIZE_Z = 16;

    public static final int BLOCK_COUNT = SIZE_X * SIZE_Y * SIZE_Z;

    public static final String OBJECT_TYPE = MapChunk.class.getSimpleName();

    /**
     * World position of this chunk's origin.
     */
    public GameBlockPos pos = new GameBlockPos();

    /**
     * CID of the parent map or region.
     */
    public int parent;

    /**
     * Blocks in x-major order: index = x + SIZE_X * (y + SIZE_Y * z)
     */
    private final MapBlock[] blocks = new MapBlock[BLOCK_COUNT];

    public MapChunk() {
    }

    public MapChunk(GameBlockPos pos) {
        this.pos = Objects.requireNonNull(pos);
    }

    public MapChunk(int parent, GameBlockPos pos) {
        this.parent = parent;
        this.pos = Objects.requireNonNull(pos);
    }

    /**
     * Returns the block, or null if no block is stored at these local coordinates.
     */
    public MapBlock getBlock(int x, int y, int z) {
        return blocks[index(x, y, z)];
    }

    /** Stores a block at these local coordinates; null clears the entry. */
    public void setBlock(int x, int y, int z, MapBlock block) {
        blocks[index(x, y, z)] = block;
    }

    /** Returns the array index for local chunk coordinates. */
    public static int index(int x, int y, int z) {
        if (x < 0 || x >= SIZE_X || y < 0 || y >= SIZE_Y || z < 0 || z >= SIZE_Z) {
            throw new IndexOutOfBoundsException(
                    "Local block position outside chunk: (" + x + ", " + y + ", " + z + ")");
        }
        return x + SIZE_X * (y + SIZE_Y * z);
    }
}

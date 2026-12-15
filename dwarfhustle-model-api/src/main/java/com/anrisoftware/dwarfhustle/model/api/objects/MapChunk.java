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

import static com.anrisoftware.dwarfhustle.model.api.objects.ExternalizableUtils.getInt;
import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlock.BLOCK_BYTES;
import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlock.initializeEmptyBlocks;
import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlock.readMapBlock;
import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlock.writeMapBlock;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.Arrays;
import java.util.Objects;

import com.github.luben.zstd.Zstd;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

/**
 * Fixed-size map chunk. Block data is kept as a packed byte array while active
 * and stored as an independent Zstandard frame while inactive.
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@ToString(exclude = { "blocks", "compressedBlocks" })
@Getter
@Setter
public class MapChunk implements Serializable {

    private static final long serialVersionUID = 2L;

    public static final int SIZE_X = 16;

    public static final int SIZE_Y = 16;

    public static final int SIZE_Z = 16;

    public static final int BLOCK_COUNT = SIZE_X * SIZE_Y * SIZE_Z;

    public static final int RAW_BYTES = BLOCK_COUNT * BLOCK_BYTES;

    public static final int OBJECT_TYPE = MapChunk.class.getSimpleName().hashCode();

    private static final int ZSTD_LEVEL = 3;

    /**
     * World position of this chunk's origin.
     */
    public GameBlockPos pos = new GameBlockPos();

    /**
     * Compressed independent frame for this chunk.
     */
    private byte[] compressedBlocks;

    /**
     * Uncompressed packed blocks; populated only while this chunk is active.
     */
    private transient byte[] blocks;

    public MapChunk() {
        this(new GameBlockPos());
    }

    public MapChunk(GameBlockPos pos) {
        this.pos = Objects.requireNonNull(pos, "pos");
        this.blocks = new byte[RAW_BYTES];
        initializeEmptyBlocks(this.blocks, BLOCK_COUNT);
    }

    /**
     * Read a block using local coordinates in the range [0, 16).
     */
    public synchronized MapBlock getBlock(int x, int y, int z) {
        final int index = index(x, y, z);
        final int offset = index * BLOCK_BYTES;
        final byte[] data = activateBytes();
        return readMapBlock(new MapBlock(new GameBlockPos(pos.x + x, pos.y + y, pos.z + z)), data, offset);
    }

    /**
     * Read the packed properties using local coordinates in the range [0, 16).
     */
    synchronized int getBlockProperties(int x, int y, int z) {
        return getInt(activateBytes(), index(x, y, z) * BLOCK_BYTES);
    }

    /**
     * Store a block using local coordinates in the range [0, 16).
     */
    public synchronized void setBlock(int x, int y, int z, MapBlock block) {
        Objects.requireNonNull(block, "block");
        final int offset = index(x, y, z) * BLOCK_BYTES;
        final byte[] data = activateBytes();
        writeMapBlock(block, data, offset);
        compressedBlocks = null;
    }

    /**
     * Activate/decompress this chunk. GameMap manages that only one is active.
     */
    public synchronized byte[] activate() {
        final byte[] data = activateBytes();
        compressedBlocks = null;
        return data;
    }

    synchronized byte[] activateForMap() {
        return activateBytes();
    }

    private byte[] activateBytes() {
        if (blocks == null) {
            if (compressedBlocks == null) {
                blocks = new byte[RAW_BYTES];
                initializeEmptyBlocks(blocks, BLOCK_COUNT);
            } else {
                blocks = Zstd.decompress(compressedBlocks, RAW_BYTES);
                if (blocks.length != RAW_BYTES) {
                    blocks = null;
                    throw new IllegalStateException("Invalid decompressed map chunk length");
                }
            }
        }
        return blocks;
    }

    /**
     * Compress and release the uncompressed block storage.
     */
    public synchronized void deactivate() {
        if (blocks != null) {
            compressIfNeeded();
            blocks = null;
        }
    }

    public synchronized boolean isActive() {
        return blocks != null;
    }

    /**
     * Returns a compressed snapshot, creating a new frame if the active data
     * has changed.
     */
    public synchronized byte[] getCompressedBlocks() {
        compressIfNeeded();
        return compressedBlocks == null ? new byte[0] : Arrays.copyOf(compressedBlocks, compressedBlocks.length);
    }

    private void compressIfNeeded() {
        if (blocks != null && compressedBlocks == null) {
            compressedBlocks = Zstd.compress(blocks, ZSTD_LEVEL);
        }
    }

    /**
     * Install a compressed chunk frame, leaving it inactive until first access.
     */
    public synchronized void setCompressedBlocks(byte[] compressedBlocks) {
        Objects.requireNonNull(compressedBlocks, "compressedBlocks");
        this.compressedBlocks = Arrays.copyOf(compressedBlocks, compressedBlocks.length);
        this.blocks = null;
    }

    public synchronized int getCompressedSize() {
        return getCompressedBlocks().length;
    }

    public static int index(int x, int y, int z) {
        if (x < 0 || x >= SIZE_X || y < 0 || y >= SIZE_Y || z < 0 || z >= SIZE_Z) {
            throw new IndexOutOfBoundsException(
                    "Local block position outside chunk: (" + x + ", " + y + ", " + z + ")");
        }
        return x + SIZE_X * (y + SIZE_Y * z);
    }

    /**
     * Writes chunk metadata and its compressed payload to the model stream.
     */
    public synchronized void writeStream(DataOutput out) throws IOException {
        pos.writeStream(out);
        final byte[] compressed = getCompressedBlocks();
        out.writeInt(compressed.length);
        out.write(compressed);
    }

    /**
     * Reads chunk metadata and compressed payload from the model stream.
     */
    public void readStream(DataInput in) throws IOException {
        pos.readStream(in);
        final int length = in.readInt();
        if (length < 0 || length > RAW_BYTES + 1024) {
            throw new IOException("Invalid compressed map chunk length: " + length);
        }
        final byte[] compressed = new byte[length];
        in.readFully(compressed);
        setCompressedBlocks(compressed);
    }

    private synchronized void writeObject(ObjectOutputStream out) throws IOException {
        getCompressedBlocks();
        out.defaultWriteObject();
    }

    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        blocks = null;
    }
}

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

    /**
     * Packed record: flags, parent, material, object, temperature and lux (six
     * ints).
     */
    public static final int BLOCK_BYTES = Integer.BYTES * 6;

    public static final int RAW_BYTES = BLOCK_COUNT * BLOCK_BYTES;

    public static final int OBJECT_TYPE = MapChunk.class.getSimpleName().hashCode();

    private static final int ZSTD_LEVEL = 3;

    /**
     * World position of this chunk's origin.
     */
    public GameBlockPos pos = new GameBlockPos();

    /**
     * Parent chunk ID, if applicable.
     */
    public int parent;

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
        initializeEmptyBlocks(this.blocks);
    }

    public MapChunk(int parent, GameBlockPos pos) {
        this(pos);
        this.parent = parent;
    }

    private static void initializeEmptyBlocks(byte[] data) {
        for (int i = 0; i < BLOCK_COUNT; i++) {
            putInt(data, i * BLOCK_BYTES + 2 * Integer.BYTES, -1); // material
            putInt(data, i * BLOCK_BYTES + 3 * Integer.BYTES, -1); // object
        }
    }

    /**
     * Read a block using local coordinates in the range [0, 16).
     */
    public synchronized MapBlock getBlock(int x, int y, int z) {
        final int index = index(x, y, z);
        final int offset = index * BLOCK_BYTES;
        final byte[] data = activate();
        final MapBlock block = new MapBlock(new GameBlockPos(pos.x + x, pos.y + y, pos.z + z));
        block.p = new PropertiesSet(getInt(data, offset));
        block.parent = getInt(data, offset + Integer.BYTES);
        block.material = getInt(data, offset + 2 * Integer.BYTES);
        block.object = getInt(data, offset + 3 * Integer.BYTES);
        block.temp = getInt(data, offset + 4 * Integer.BYTES);
        block.lux = getInt(data, offset + 5 * Integer.BYTES);
        return block;
    }

    /**
     * Store a block using local coordinates in the range [0, 16).
     */
    public synchronized void setBlock(int x, int y, int z, MapBlock block) {
        Objects.requireNonNull(block, "block");
        final int offset = index(x, y, z) * BLOCK_BYTES;
        final byte[] data = activate();
        putInt(data, offset, block.p == null ? 0 : block.p.bits);
        putInt(data, offset + Integer.BYTES, block.parent);
        putInt(data, offset + 2 * Integer.BYTES, block.material);
        putInt(data, offset + 3 * Integer.BYTES, block.object);
        putInt(data, offset + 4 * Integer.BYTES, block.temp);
        putInt(data, offset + 5 * Integer.BYTES, block.lux);
        compressedBlocks = null;
    }

    /**
     * Activate/decompress this chunk. GameMap manages that only one is active.
     */
    public synchronized byte[] activate() {
        return activateBytes();
    }

    private byte[] activateBytes() {
        if (blocks == null) {
            if (compressedBlocks == null) {
                blocks = new byte[RAW_BYTES];
                initializeEmptyBlocks(blocks);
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
            compressedBlocks = Zstd.compress(blocks, ZSTD_LEVEL);
            blocks = null;
        }
    }

    public synchronized boolean isActive() {
        return blocks != null;
    }

    /**
     * Returns a compressed snapshot, refreshing the frame if data is active.
     */
    public synchronized byte[] getCompressedBlocks() {
        if (blocks != null) {
            compressedBlocks = Zstd.compress(blocks, ZSTD_LEVEL);
        }
        return compressedBlocks == null ? new byte[0] : Arrays.copyOf(compressedBlocks, compressedBlocks.length);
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

    private static int getInt(byte[] data, int offset) {
        return (data[offset] & 0xff) << 24 | (data[offset + 1] & 0xff) << 16 | (data[offset + 2] & 0xff) << 8
                | data[offset + 3] & 0xff;
    }

    private static void putInt(byte[] data, int offset, int value) {
        data[offset] = (byte) (value >>> 24);
        data[offset + 1] = (byte) (value >>> 16);
        data[offset + 2] = (byte) (value >>> 8);
        data[offset + 3] = (byte) value;
    }

    /**
     * Writes chunk metadata and its compressed payload to the model stream.
     */
    public synchronized void writeStream(DataOutput out) throws IOException {
        out.writeInt(pos.x);
        out.writeInt(pos.y);
        out.writeInt(pos.z);
        out.writeInt(parent);
        final byte[] compressed = getCompressedBlocks();
        out.writeInt(compressed.length);
        out.write(compressed);
    }

    /**
     * Reads chunk metadata and compressed payload from the model stream.
     */
    public void readStream(DataInput in) throws IOException {
        pos = new GameBlockPos(in.readInt(), in.readInt(), in.readInt());
        parent = in.readInt();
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

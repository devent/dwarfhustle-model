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

import static com.anrisoftware.dwarfhustle.model.api.objects.ExternalizableUtils.readStreamIntCollection;
import static com.anrisoftware.dwarfhustle.model.api.objects.ExternalizableUtils.readStreamIntLongMultimap;
import static com.anrisoftware.dwarfhustle.model.api.objects.ExternalizableUtils.readStreamIntObjectMapReader;
import static com.anrisoftware.dwarfhustle.model.api.objects.ExternalizableUtils.writeStreamIntCollection;
import static com.anrisoftware.dwarfhustle.model.api.objects.ExternalizableUtils.writeStreamIntLongMultimap;
import static com.anrisoftware.dwarfhustle.model.api.objects.ExternalizableUtils.writeStreamIntObjectMap;
import static com.anrisoftware.dwarfhustle.model.api.objects.GameBlockPos.calcIndex;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;
import java.io.Serializable;
import java.time.ZoneOffset;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;

import org.eclipse.collections.api.collection.MutableCollection;
import org.eclipse.collections.api.factory.primitive.IntLists;
import org.eclipse.collections.api.factory.primitive.IntObjectMaps;
import org.eclipse.collections.api.factory.primitive.IntSets;
import org.eclipse.collections.api.list.primitive.MutableIntList;
import org.eclipse.collections.api.map.primitive.IntObjectMap;
import org.eclipse.collections.api.map.primitive.MutableIntObjectMap;
import org.eclipse.collections.api.multimap.MutableMultimap;
import org.eclipse.collections.api.set.primitive.IntSet;
import org.eclipse.collections.api.set.primitive.MutableIntSet;
import org.eclipse.collections.impl.factory.Multimaps;

import com.google.auto.service.AutoService;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.SneakyThrows;
import lombok.ToString;
import lombok.val;

/**
 * Information about the game.
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
@Data
@AutoService(StoredObject.class)
public class GameMap extends GameObject implements StoredObject {

    public static GameMap getGameMap(ObjectsGetter og, long id) {
        return og.get(OBJECT_TYPE, id);
    }

    public static void setGameMap(ObjectsSetter os, GameMap gm) {
        os.set(OBJECT_TYPE, gm);
    }

    public static final int OBJECT_TYPE = GameMap.class.getSimpleName().hashCode();

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Serializable rid;

    private long name;
    private int width;
    private int height;
    private int depth;
    private long world;
    private ZoneOffset timeZone = ZoneOffset.of("Z");
    private MapArea area = new MapArea();
    private float[] cameraPos = new float[3];
    private float[] cameraRot = new float[4];
    private GameBlockPos cursor = new GameBlockPos(0, 0, 0);
    private float[] sunPos = new float[3];
    private int climateZone;

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private IntObjectMap<AtomicInteger> filledBlocks;

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private MutableIntList selectedBlocks;

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private long cursorObject = 0;

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private final Semaphore objectsLock;

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private long selectedObjectId = 0;

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private int selectedObjectType = 0;

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private MutableMultimap<Integer, Long> typesObjects;

    /** Chunk origin and key lookup. The key is the chunk origin linear block index. */
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private final ConcurrentHashMap<Integer, MapChunk> chunks = new ConcurrentHashMap<>();

    /** Currently decompressed chunk; switching deactivates and compresses the old chunk. */
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private volatile MapChunk activeChunk;

    public GameMap() {
        final MutableIntObjectMap<AtomicInteger> filledBlocks = IntObjectMaps.mutable.withInitialCapacity(100);
        this.filledBlocks = filledBlocks.asSynchronized();
        final MutableIntList selectedBlocks = IntLists.mutable.empty();
        this.selectedBlocks = selectedBlocks.asSynchronized();
        this.objectsLock = new Semaphore(1);
        final MutableMultimap<Integer, Long> typesObjects = Multimaps.mutable.set.empty();
        this.typesObjects = typesObjects.asSynchronized();
    }

    public GameMap(long id, int width, int height, int depth) {
        super(id);
        this.width = width;
        this.height = height;
        this.depth = depth;
        final MutableIntObjectMap<AtomicInteger> filledBlocks = IntObjectMaps.mutable
                .withInitialCapacity(width * height * depth);
        this.filledBlocks = filledBlocks.asSynchronized();
        final MutableIntList selectedBlocks = IntLists.mutable.empty();
        this.selectedBlocks = selectedBlocks.asSynchronized();
        this.objectsLock = new Semaphore(1);
        final MutableMultimap<Integer, Long> typesObjects = Multimaps.mutable.set.empty();
        this.typesObjects = typesObjects.asSynchronized();
    }

    public GameMap(byte[] idbuf, int width, int height, int depth) {
        this(toId(idbuf), width, height, depth);
    }

    @Override
    public int getObjectType() {
        return OBJECT_TYPE;
    }

    public int getSize() {
        return depth * height * width;
    }

    public int getBlocksCount() {
        return getSize();
    }

    public void setCameraPos(float x, float y, float z) {
        this.cameraPos[0] = x;
        this.cameraPos[1] = y;
        this.cameraPos[2] = z;
    }

    public void setCameraRot(float[] rot) {
        this.cameraRot = rot;
    }

    public void setCameraRot(float x, float y, float z, float w) {
        this.cameraRot[0] = x;
        this.cameraRot[1] = y;
        this.cameraRot[2] = z;
        this.cameraRot[3] = w;
    }

    public void setCursor(int x, int y, int z) {
        this.cursor = new GameBlockPos(x, y, z);
    }

    public void addCursorZ(int dd) {
        setCursor(new GameBlockPos(this.cursor.x, this.cursor.y, this.cursor.z + dd));
    }

    public boolean isCursor(int x, int y, int z) {
        return this.cursor.equals(x, y, z);
    }

    public int getCursorZ() {
        return this.cursor.z;
    }

    public void setCursorZ(int z) {
        setCursor(new GameBlockPos(this.cursor.x, this.cursor.y, z));
    }

    public void setSunPosition(float x, float y, float z) {
        this.sunPos[0] = x;
        this.sunPos[1] = y;
        this.sunPos[2] = z;
    }

    /**
     * Registers a chunk. Switching to another chunk automatically decompresses it
     * and compresses the previous active chunk.
     */
    public synchronized void addChunk(MapChunk chunk) {
        if (chunk == null) {
            throw new IllegalArgumentException("chunk must not be null");
        }
        chunks.put(chunkKey(chunk.pos.x, chunk.pos.y, chunk.pos.z), chunk);
    }

    public synchronized void removeChunk(MapChunk chunk) {
        if (chunk == null) {
            return;
        }
        chunks.remove(chunkKey(chunk.pos.x, chunk.pos.y, chunk.pos.z), chunk);
        if (activeChunk == chunk) {
            chunk.deactivate();
            activeChunk = null;
        }
    }

    private int chunkKey(int x, int y, int z) {
        final int cx = Math.floorDiv(x, MapChunk.SIZE_X);
        final int cy = Math.floorDiv(y, MapChunk.SIZE_Y);
        final int cz = Math.floorDiv(z, MapChunk.SIZE_Z);
        return calcIndex(width, height, depth, 0, 0, 0,
                cx * MapChunk.SIZE_X, cy * MapChunk.SIZE_Y, cz * MapChunk.SIZE_Z);
    }

    public synchronized MapChunk activateChunk(int x, int y, int z) {
        checkBounds(x, y, z);
        final int key = chunkKey(x, y, z);
        final MapChunk chunk = chunks.get(key);
        if (chunk == null) {
            throw new IllegalArgumentException("No map chunk exists at (" + x + ", " + y + ", " + z + ")");
        }
        if (activeChunk != chunk) {
            if (activeChunk != null) {
                activeChunk.deactivate();
            }
            chunk.activate();
            activeChunk = chunk;
        }
        return chunk;
    }

    public synchronized void deactivateChunks() {
        if (activeChunk != null) {
            activeChunk.deactivate();
            activeChunk = null;
        }
    }

    public synchronized MapBlock getMapBlock(int x, int y, int z) {
        checkBounds(x, y, z);
        final MapChunk chunk = activateChunk(x, y, z);
        return chunk.getBlock(x - chunk.pos.x, y - chunk.pos.y, z - chunk.pos.z);
    }

    public synchronized void setMapBlock(int x, int y, int z, MapBlock block) {
        checkBounds(x, y, z);
        final MapChunk chunk = activateChunk(x, y, z);
        chunk.setBlock(x - chunk.pos.x, y - chunk.pos.y, z - chunk.pos.z, block);
    }

    public MapChunk getActiveChunk() {
        return activeChunk;
    }

    public int getChunksCount() {
        return chunks.size();
    }

    public java.util.Collection<MapChunk> getChunks() {
        return java.util.Collections.unmodifiableCollection(chunks.values());
    }

    private void checkBounds(int x, int y, int z) {
        if (x < 0 || x >= width || y < 0 || y >= height || z < 0 || z >= depth) {
            throw new IndexOutOfBoundsException("Block position outside map: (" + x + ", " + y + ", " + z + ")");
        }
    }

    public void addFilledBlock(int cid, int index) {
        final var filledBlocks = (MutableIntObjectMap<AtomicInteger>) this.filledBlocks;
        filledBlocks.getIfAbsentPut(index, new AtomicInteger(0)).updateAndGet(it -> {
            it++;
            return it;
        });
    }

    public void removeFilledBlock(int cid, int index) {
        final var filledBlocks = (MutableIntObjectMap<AtomicInteger>) this.filledBlocks;
        filledBlocks.getIfAbsentPut(index, new AtomicInteger(0)).updateAndGet(it -> {
            it--;
            if (it == 0) {
                filledBlocks.remove(index);
            }
            return it;
        });
    }

    public boolean isFilledBlock(MapBlock mb) {
        final int index = GameBlockPos.calcIndex(this, mb.getPos());
        final var count = this.filledBlocks.get(index);
        return count != null && count.get() > 0;
    }

    @Override
    public void writeExternal(ObjectOutput out) throws IOException {
        writeStream(out);
    }

    @Override
    public void readExternal(ObjectInput in) throws IOException, ClassNotFoundException {
        readStream(in);
    }

    @Override
    public void writeStream(DataOutput out) throws IOException {
        super.writeStream(out);
        out.writeLong(this.name);
        out.writeInt(this.width);
        out.writeInt(this.height);
        out.writeInt(this.depth);
        out.writeLong(this.world);
        out.writeUTF(this.timeZone.getId());
        this.area.writeStream(out);
        out.writeFloat(this.cameraPos[0]);
        out.writeFloat(this.cameraPos[1]);
        out.writeFloat(this.cameraPos[2]);
        out.writeFloat(this.cameraRot[0]);
        out.writeFloat(this.cameraRot[1]);
        out.writeFloat(this.cameraRot[2]);
        out.writeFloat(this.cameraRot[3]);
        this.cursor.writeStream(out);
        out.writeFloat(this.sunPos[0]);
        out.writeFloat(this.sunPos[1]);
        out.writeFloat(this.sunPos[2]);
        out.writeInt(this.climateZone);
        writeStreamIntObjectMap(out, this.filledBlocks, this::writeAtomicInt);
        writeStreamIntCollection(out, selectedBlocks.size(), selectedBlocks);
        out.writeLong(this.cursorObject);
        out.writeInt(selectedObjectType);
        out.writeLong(selectedObjectId);
        writeStreamIntLongMultimap(out, typesObjects);

        deactivateChunks();
        out.writeInt(chunks.size());
        for (final MapChunk chunk : chunks.values()) {
            chunk.writeStream(out);
        }
    }

    @SneakyThrows
    private void writeAtomicInt(DataOutput out, AtomicInteger i) {
        out.writeInt(i.get());
    }

    @Override
    public void readStream(DataInput in) throws IOException {
        super.readStream(in);
        this.name = in.readLong();
        this.width = in.readInt();
        this.height = in.readInt();
        this.depth = in.readInt();
        this.world = in.readLong();
        this.timeZone = ZoneOffset.of(in.readUTF());
        this.area.readStream(in);
        this.cameraPos[0] = in.readFloat();
        this.cameraPos[1] = in.readFloat();
        this.cameraPos[2] = in.readFloat();
        this.cameraRot[0] = in.readFloat();
        this.cameraRot[1] = in.readFloat();
        this.cameraRot[2] = in.readFloat();
        this.cameraRot[3] = in.readFloat();
        this.cursor.readStream(in);
        this.sunPos[0] = in.readFloat();
        this.sunPos[1] = in.readFloat();
        this.sunPos[2] = in.readFloat();
        this.climateZone = in.readInt();
        final var filledBlocks = readStreamIntObjectMapReader(in, this::readAtomicInt);
        this.filledBlocks = filledBlocks.asSynchronized();
        final MutableIntList selectedBlocks = (MutableIntList) readStreamIntCollection(in);
        this.selectedBlocks = selectedBlocks.asSynchronized();
        this.cursorObject = in.readLong();
        this.selectedObjectType = in.readInt();
        this.selectedObjectId = in.readLong();
        final var typesObjects = readStreamIntLongMultimap(in, () -> Multimaps.mutable.set.empty());
        this.typesObjects = typesObjects.asSynchronized();

        chunks.clear();
        activeChunk = null;
        final int chunksCount = in.readInt();
        if (chunksCount < 0 || chunksCount > (long) ((width + 15) / 16) * ((height + 15) / 16) * ((depth + 15) / 16)) {
            throw new IOException("Invalid map chunk count: " + chunksCount);
        }
        for (int i = 0; i < chunksCount; i++) {
            final MapChunk chunk = new MapChunk();
            chunk.readStream(in);
            if (!chunk.pos.isInside(0, 0, 0, width, height, depth)) {
                throw new IOException("Map chunk outside map bounds: " + chunk.pos);
            }
            addChunk(chunk);
        }
    }

    @SneakyThrows
    private AtomicInteger readAtomicInt(DataInput in) {
        return new AtomicInteger(in.readInt());
    }

    public void clearSelectedBlocks() {
        selectedBlocks.clear();
    }

    public void addSelectedBlock(int index) {
        selectedBlocks.add(index);
    }

    public void addSelectedBlock(GameBlockPos pos) {
        selectedBlocks.add(GameBlockPos.calcIndex(this, pos));
    }

    public boolean isSelectedBlock(int x, int y, int z) {
        return !selectedBlocks.isEmpty() && selectedBlocks.contains(calcIndex(this, x, y, z));
    }

    public IntSet getFilledBlocksIndices() {
        MutableIntSet set = IntSets.mutable.withInitialCapacity(filledBlocks.size());
        for (val entry : filledBlocks.keyValuesView()) {
            if (entry.getTwo().get() > 0) {
                set.add(entry.getOne());
            }
        }
        return set.asUnmodifiable();
    }

    public AutoCloseable acquireLockMapObjects() throws InterruptedException {
        objectsLock.acquire();
        return () -> objectsLock.release();
    }

    public void setSelectedObject(int type, long id) {
        this.selectedObjectId = id;
        this.selectedObjectType = type;
    }

    public void clearSelectedObject() {
        this.selectedObjectId = 0;
        this.selectedObjectType = 0;
    }

    public void addTypeObject(int type, long id) {
        typesObjects.put(type, id);
    }

    public void removeTypeObject(int type, long id) {
        typesObjects.remove(type, id);
    }

    public MutableCollection<Long> getObjectForType(int type) {
        return typesObjects.get(type);
    }
}

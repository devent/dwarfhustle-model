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

import static com.anrisoftware.dwarfhustle.model.api.objects.ExternalizableUtils.readStreamLongIntMap;
import static com.anrisoftware.dwarfhustle.model.api.objects.ExternalizableUtils.writeStreamLongIntMap;
import static com.anrisoftware.dwarfhustle.model.api.objects.GameBlockPos.calcIndex;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Optional;

import org.eclipse.collections.api.factory.primitive.LongIntMaps;
import org.eclipse.collections.api.map.primitive.MutableLongIntMap;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * Stores the IDs of the {@link GameMapObject}s that are on the map block with
 * the specified coordinates.
 * <p>
 * The {@link GameMapObject}s are stored in a separate {@code map_objects} cache
 * because the ID is the index that encodes the map block x/y/z coordinates.
 * <p>
 * Each time a game object is created on the map it will be added to one
 * {@link MapBlockObjects} with the index that encodes the map block x/y/z
 * coordinates. That way we can retrieve all game objects on the block with the
 * x/y/z coordinated.
 * <p>
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@NoArgsConstructor
@ToString(callSuper = true)
@EqualsAndHashCode(onlyExplicitlyIncluded = true, callSuper = false)
@Data
public class MapBlockObjects extends GameObject {

    public static final int OBJECT_TYPE = MapBlockObjects.class.getSimpleName().hashCode();

    public static MapBlockObjects setMapBlockObjects(ObjectsSetter os, MapBlockObjects mo) {
        os.set(MapBlockObjects.OBJECT_TYPE, mo);
        return mo;
    }

    public static Optional<MapBlockObjects> getMapBlockObjects(ObjectsGetter og, GameMap gm, GameBlockPos pos) {
        return getMapBlockObjects(og, gm, pos.getX(), pos.getY(), pos.getZ());
    }

    public static Optional<MapBlockObjects> getMapBlockObjects(ObjectsGetter og, GameMap gm, int x, int y, int z) {
        return getMapBlockObjects(og, gm, calcIndex(gm, x, y, z));
    }

    public static Optional<MapBlockObjects> getMapBlockObjects(ObjectsGetter og, GameMap gm, int index) {
        return og.get(MapBlockObjects.OBJECT_TYPE, index);
    }

    /**
     * Stores the {@link GameMapObject} IDs to type.
     */
    private MutableLongIntMap oids = LongIntMaps.mutable.withInitialCapacity(10).asSynchronized();

    public MapBlockObjects(int index) {
        super(index);
    }

    public MapBlockObjects(int index, int type, long oid) {
        addObject(type, oid);
    }

    public MapBlockObjects(long id, GameMap gm, GameMapObject o) {
        this(calcIndex(gm, o.getPos()), o.getObjectType(), o.getId());
    }

    /**
     * Return the block index.
     */
    public int getIndex() {
        return (int) getId();
    }

    @Override
    public int getObjectType() {
        return OBJECT_TYPE;
    }

    /**
     * Adds the object to the map block.
     *
     * @param type the {@link GameObject#getObjectType()}.
     * @param id   the {@link GameObject#getId()}.
     * @return <code>true</code> if the object was added, <code>false</code> if the
     *         object was already on the map.
     */
    public boolean addObject(int type, long id) {
        if (oids.containsKey(id)) {
            return false;
        } else {
            oids.put(id, type);
            return true;
        }
    }

    /**
     * Adds the object to the map block.
     *
     * @param go the {@link GameMapObject}.
     * @return <code>true</code> if the object was added, <code>false</code> if the
     *         object was already on the map.
     */
    public boolean addObject(GameMapObject go) {
        return addObject(go.getObjectType(), go.getId());
    }

    /**
     * Removes the object to the map block.
     *
     * @param id the {@link GameObject#getId()}.
     * @return <code>true</code> if the object was removed, <code>false</code> if
     *         the object was already removed the map.
     */
    public boolean removeObject(long id) {
        if (oids.containsKey(id)) {
            oids.remove(id);
            return true;
        }
        return false;
    }

    /**
     * Removes the object to the map block.
     *
     * @param go the {@link GameMapObject}.
     * @return <code>true</code> if the object was removed, <code>false</code> if
     *         the object was already removed the map.
     */
    public boolean removeObject(GameMapObject go) {
        return removeObject(go.getId());
    }

    /**
     * Returns if the map block have no objects.
     */
    public boolean isEmpty() {
        return oids.isEmpty();
    }

    @Override
    public void writeStream(DataOutput out) throws IOException {
        out.writeInt((int) getId());
        writeStreamLongIntMap(out, oids);
    }

    @Override
    public void readStream(DataInput in) throws IOException {
        this.setId(in.readInt());
        this.oids = ((MutableLongIntMap) readStreamLongIntMap(in)).asSynchronized();
    }

}

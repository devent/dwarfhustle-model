/*
 * dwarfhustle-model-knowledge - Manages the compile dependencies for the model.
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
package com.anrisoftware.dwarfhustle.model.knowledge.evrete;

import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlockFlags.EMPTY;
import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlockFlags.FILLED;
import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlockFlags.LIQUID;
import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlockFlags.RAMP;
import static com.anrisoftware.dwarfhustle.model.api.objects.NeighboringDir.DIRS_PERPENDICULAR_SAME_LEVEL;
import static com.anrisoftware.dwarfhustle.model.api.objects.NeighboringDir.DIRS_SAME_LEVEL;
import static com.anrisoftware.dwarfhustle.model.api.objects.NeighboringDir.E;
import static com.anrisoftware.dwarfhustle.model.api.objects.NeighboringDir.N;
import static com.anrisoftware.dwarfhustle.model.api.objects.NeighboringDir.S;
import static com.anrisoftware.dwarfhustle.model.api.objects.NeighboringDir.SE;
import static com.anrisoftware.dwarfhustle.model.api.objects.NeighboringDir.U;
import static com.anrisoftware.dwarfhustle.model.api.objects.NeighboringDir.W;

import com.anrisoftware.dwarfhustle.model.api.objects.GameBlockPos;
import com.anrisoftware.dwarfhustle.model.api.objects.GameMap;
import com.anrisoftware.dwarfhustle.model.api.objects.MapBlockFlags;
import com.anrisoftware.dwarfhustle.model.api.objects.MapChunk;
import com.anrisoftware.dwarfhustle.model.api.objects.NeighboringDir;

import lombok.ToString;

/**
 * Terrain block fact.
 * <p>
 * 
 */
@ToString
public class BlockFact {

    @ToString.Exclude
    public final GameMap gm;

    public final int x;

    public final int y;

    public final int z;

    public final int w;

    public final int h;

    public final int d;

    public BlockFact(GameMap gm, int x, int y, int z) {
        this.gm = gm;
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = gm.getWidth();
        this.h = gm.getHeight();
        this.d = gm.getDepth();
    }

    public GameBlockPos getPos() {
        return new GameBlockPos(x, y, z);
    }

    public MapChunk getChunk() {
        return gm.activateChunk(x, y, z);
    }

    public int getW1() {
        return w - 1;
    }

    public int getH1() {
        return h - 1;
    }

    public int getD1() {
        return d - 1;
    }

    public void setMaterial(int x, int y, int z, int m) {
        var block = gm.getMapBlock(x, y, z);
        block.setMaterial(m);
        gm.setMapBlock(x, y, z, block);
    }

    public void setMaterial(int m) {
        setMaterial(x, y, z, m);
    }

    public int getMaterial(int x, int y, int z) {
        return gm.getMapBlock(x, y, z).getMaterial();
    }

    public int getMaterial() {
        return getMaterial(x, y, z);
    }

    public void setObject(int x, int y, int z, int o) {
        var block = gm.getMapBlock(x, y, z);
        block.setObject(o);
        gm.setMapBlock(x, y, z, block);
    }

    public void setObject(int o) {
        setObject(x, y, z, o);
    }

    public int getObject(int x, int y, int z) {
        return gm.getMapBlock(x, y, z).getObject();
    }

    public int getObject() {
        return getObject(x, y, z);
    }

    public void setProp(int x, int y, int z, int p) {
        var block = gm.getMapBlock(x, y, z);
        block.setProperties(p);
        gm.setMapBlock(x, y, z, block);
    }

    public void setProp(int p) {
        setProp(x, y, z, p);
    }

    public int getProp(int x, int y, int z) {
        return gm.getMapBlock(x, y, z).getP().bits;
    }

    public int getProp() {
        return getProp(x, y, z);
    }

    private boolean isFlag(int p, int flags) {
        return (p & flags) == flags;
    }

    public boolean isProp(int x, int y, int z, MapBlockFlags flags) {
        return isFlag(getProp(x, y, z), flags.flag);
    }

    public boolean isProp(int x, int y, int z, int flags) {
        return isFlag(getProp(x, y, z), flags);
    }

    public boolean isProp(int x, int y, int z, MapBlockFlags flags, MapChunk chunk) {
        return isProp(x, y, z, flags.flag);
    }

    public boolean isProp(int x, int y, int z, int flags, MapChunk chunk) {
        return isProp(x, y, z, flags);
    }

    public boolean isProp(int flags) {
        return isProp(x, y, z, flags);
    }

    public boolean isProp(MapBlockFlags flags) {
        return isProp(x, y, z, flags.flag);
    }

    public void addProp(int x, int y, int z, int flags) {
        setProp(x, y, z, getProp(x, y, z) | flags);
    }

    public void addProp(int flags) {
        addProp(x, y, z, flags);
    }

    public void addProp(MapBlockFlags flags) {
        addProp(x, y, z, flags.flag);
    }

    public void removeProp(int x, int y, int z, int flags) {
        setProp(x, y, z, getProp(x, y, z) & ~flags);
    }

    public void removeProp(int flags) {
        removeProp(x, y, z, flags);
    }

    public void removeProp(MapBlockFlags flags) {
        removeProp(x, y, z, flags.flag);
    }

    public void setTemp(int x, int y, int z, int t) {
        var block = gm.getMapBlock(x, y, z);
        block.setTemp(t);
        gm.setMapBlock(x, y, z, block);
    }

    public void setTemp(int t) {
        setTemp(x, y, z, t);
    }

    public int getTemp(int x, int y, int z) {
        return gm.getMapBlock(x, y, z).getTemp();
    }

    public int getTemp() {
        return getTemp(x, y, z);
    }

    public void setLux(int x, int y, int z, int l) {
        var block = gm.getMapBlock(x, y, z);
        block.setLux(l);
        gm.setMapBlock(x, y, z, block);
    }

    public void setLux(int l) {
        setLux(x, y, z, l);
    }

    public int getLux(int x, int y, int z) {
        return gm.getMapBlock(x, y, z).getLux();
    }

    public int getLux() {
        return getLux(x, y, z);
    }

    /**
     * Returns true if the current block is not on the map edge.
     */
    public boolean isNotEdge() {
        return x > 0 && x < w && y > 0 && y < h;
    }

    /**
     * Returns true if the neighbors exist.
     */
    public boolean isNeighborsExist(NeighboringDir... dirs) {
        for (var dir : dirs) {
            int dx = x + dir.pos.x;
            int dy = y + dir.pos.y;
            int dz = z + dir.pos.z;
            if (dx < 0 || dy < 0 || dz < 0) {
                return false;
            }
            if (dx >= w || dy >= h || dz >= d) {
                return false;
            }
        }
        return true;
    }

    public boolean isNeighborsSameLevelExist() {
        return isNeighborsExist(DIRS_SAME_LEVEL);
    }

    public boolean isNeighborsSameLevelPerpExist() {
        return isNeighborsExist(DIRS_PERPENDICULAR_SAME_LEVEL);
    }

    /**
     * Returns true if all the neighbors are filled.
     */
    public boolean isNeighborsFilled(NeighboringDir... dirs) {
        return isNeighborsFlag(FILLED.flag, dirs);
    }

    /**
     * Returns true if all the neighbors are filled.
     */
    public boolean isNeighborsFilledIfExist(NeighboringDir... dirs) {
        return isNeighborsExist(dirs) && isNeighborsFlag(FILLED.flag, dirs);
    }

    /**
     * Returns true if all the neighbors are filled.
     */
    public boolean isNeighborsEmpty(NeighboringDir... dirs) {
        return isNeighborsFlag(EMPTY.flag, dirs);
    }

    /**
     * Returns true if all the neighbors are ramps.
     */
    public boolean isNeighborsRamp(NeighboringDir... dirs) {
        return isNeighborsFlag(RAMP.flag, dirs);
    }

    private boolean isNeighborsFlag(int flag, NeighboringDir... dirs) {
        for (var dir : dirs) {
            if (!isNeighborFlag(dir, flag)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns true if the neighbors on the same level are empty.
     */
    public boolean isNeighborsSameLevelEmpty() {
        return isNeighborsFlag(EMPTY.flag, DIRS_SAME_LEVEL);
    }

    /**
     * Returns true if the perpendicular neighbors on the same level are empty.
     */
    public boolean isNeighborsSameLevelPerpEmpty() {
        return isNeighborsFlag(EMPTY.flag, DIRS_PERPENDICULAR_SAME_LEVEL);
    }

    /**
     * Returns true if the neighbors on the same level are filled.
     */
    public boolean isNeighborsSameLevelFilled() {
        return isNeighborsFlag(FILLED.flag, DIRS_SAME_LEVEL);
    }

    private boolean isNeighborFlag(NeighboringDir dir, int flag) {
        if (!isNeighborsExist(dir)) {
            return false;
        }
        int dx = x + dir.pos.x;
        int dy = y + dir.pos.y;
        int dz = z + dir.pos.z;
        return isProp(dx, dy, dz, flag);
    }

    /**
     * Returns true if every block above the fact block is empty, i.e. there is
     * natural light above the fact block.
     */
    public boolean isLineOfSightUp() {
        for (int zz = z - 1; zz >= 0;) {
            final int p = getProp(x, y, zz);
            if (!isFlag(p, EMPTY.flag) && !isFlag(p, LIQUID.flag)) {
                return false;
            }
            zz--;
        }
        return true;
    }

    /**
     * Returns the index of the neighbor block.
     */
    public int getNeighbor(MapChunk chunk, NeighboringDir dir) {
        if (!isNeighborsExist(dir)) {
            return -1;
        }
        final int dx = x + dir.pos.x;
        final int dy = y + dir.pos.y;
        final int dz = z + dir.pos.z;
        return MapChunk.index(Math.floorMod(dx, MapChunk.SIZE_X), Math.floorMod(dy, MapChunk.SIZE_Y),
                Math.floorMod(dz, MapChunk.SIZE_Z));
    }

    public boolean testCornerNw() {
        boolean ret = z > 0;
        ret &= isProp(FILLED.flag);
        ret &= isNotEdge();
        ret &= !isNeighborsFilled(U);
        ret &= isNeighborsExist(N, SE, W, E, S);
        ret &= isNeighborsEmpty(N, SE, W);
        ret &= isNeighborsFilled(E, S);
        return ret;
    }
}

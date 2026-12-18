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
import java.io.Externalizable;
import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;

import org.apache.commons.lang3.StringUtils;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * X, Y and Z position of a {@link GameObject} on the game map.
 * <p>
 * Size 12 bytes
 * <ul>
 * <li>3*4(x,y,z)
 * </ul>
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@NoArgsConstructor
@AllArgsConstructor
@Getter
@EqualsAndHashCode
public class GameBlockPos implements Externalizable, StreamStorage, Cloneable {

    private static final long serialVersionUID = 1L;

    /**
     * Creates a new {@link GameBlockPos} from index.
     */
    public static GameBlockPos fromIndex(int index, int w, int h, int d) {
        return new GameBlockPos(calcX(index, w, h, d), calcY(index, w, h, d), calcZ(index, w, h, d));
    }

    /**
     * Returns the index from the x/y/z position.
     */
    public static int calcIndex(int w, int h, int d, int x, int y, int z) {
        return x + w * (y + h * z);
    }

    /**
     * Returns the index from the x/y/z position.
     */
    public static int calcIndex(GameMap gm, int x, int y, int z) {
        return calcIndex(gm.getWidth(), gm.getHeight(), gm.getDepth(), x, y, z);
    }

    /**
     * Returns the index from the x/y/z position.
     */
    public static int calcIndex(GameMap gm, GameBlockPos pos) {
        return calcIndex(gm.getWidth(), gm.getHeight(), gm.getDepth(), pos.getX(), pos.getY(), pos.getZ());
    }

    /**
     * Returns the X position from the index.
     */
    public static int calcX(int i, int w, int h, int d) {
        return calcX(i, w);
    }

    /**
     * Returns the X position from the index.
     */
    public static int calcX(int i, int w) {
        return i % w;
    }

    /**
     * Returns the Y position from the index.
     */
    public static int calcY(int i, int w, int h, int d) {
        return calcY(i, w, h);
    }

    /**
     * Returns the Y position from the index.
     */
    public static int calcY(int i, int w, int h) {
        return (i / w) % h;
    }

    /**
     * Returns the Z position from the index.
     */
    public static int calcZ(int i, int w, int h, int d) {
        return calcZ(i, w, h);
    }

    /**
     * Returns the Z position from the index.
     */
    public static int calcZ(int i, int w, int h) {
        return i / (w * h);
    }

    /**
     * X position on the game map
     */
    public int x = -1;

    /**
     * Y position on the game map
     */
    public int y = -1;

    /**
     * Z position on the game map
     */
    public int z = -1;

    public GameBlockPos(GameBlockPos that) {
        this.x = that.x;
        this.y = that.y;
        this.z = that.z;
    }

    public int getDiffX(GameBlockPos pos) {
        return x - pos.x;
    }

    public int getDiffY(GameBlockPos pos) {
        return y - pos.y;
    }

    public int getDiffZ(GameBlockPos pos) {
        return z - pos.z;
    }

    @Override
    public String toString() {
        return toSaveString();
    }

    /**
     * Returns string that can be used to store the block position: {@code X/Y/Z}
     */
    public String toSaveString() {
        return getX() + "/" + getY() + "/" + getZ();
    }

    /**
     * Returns the {@link GameBlockPos} parsed from the string.
     */
    public static GameBlockPos parse(String s) {
        final var split = StringUtils.split(s, "/");
        final var pos = new GameBlockPos(toInt(split[0]), toInt(split[1]), toInt(split[2]));
        return pos;
    }

    private static int toInt(String s) {
        return Integer.parseInt(s);
    }

    public GameBlockPos add(GameBlockPos p) {
        return new GameBlockPos(x + p.x, y + p.y, z + p.z);
    }

    public GameBlockPos add(int x, int y, int z) {
        return new GameBlockPos(this.x + x, this.y + y, this.z + z);
    }

    public GameBlockPos addX(int n) {
        return new GameBlockPos(x + n, y, z);
    }

    public GameBlockPos addY(int n) {
        return new GameBlockPos(x, y + n, z);
    }

    public GameBlockPos addZ(int n) {
        return new GameBlockPos(x, y, z + n);
    }

    public GameBlockPos mul(int n) {
        return new GameBlockPos(x * n, y * n, z * n);
    }

    public boolean isEqual(int x2, int y2, int z2) {
        return x == x2 && y == y2 && z == z2;
    }

    public boolean isNegative() {
        return x < 0 || y < 0 || z < 0;
    }

    public boolean isOutBounds(int w, int h, int d) {
        return x >= w || y >= h || z >= d;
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
        out.writeInt(x);
        out.writeInt(y);
        out.writeInt(z);
    }

    @Override
    public void readStream(DataInput in) throws IOException {
        this.x = in.readInt();
        this.y = in.readInt();
        this.z = in.readInt();
    }

    @Override
    public GameBlockPos clone() {
        return new GameBlockPos(this);
    }

    public int getHash() {
        int c = (short) x;
        c = (c << 10) | ((short) y);
        c = (c << 10) | ((short) z);
        return c;
    }

    public boolean equals(int x2, int y2, int z2) {
        return isEqual(x2, y2, z2);
    }

    public void set(GameBlockPos pos) {
        this.x = pos.x;
        this.y = pos.y;
        this.z = pos.z;
    }

    public boolean canAddX(int v, int w) {
        return x + v > -1 && x + v < w;
    }

    public boolean canAddY(int v, int h) {
        return y + v > -1 && y + v < h;
    }

    public boolean canAddZ(int v, int d) {
        return z + v > -1 && z + v < d;
    }

}

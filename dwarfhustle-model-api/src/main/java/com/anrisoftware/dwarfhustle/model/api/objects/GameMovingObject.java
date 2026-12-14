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

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * Object that can move on the game map.
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@NoArgsConstructor
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
@Data
public abstract class GameMovingObject extends GameMapObject {

    public float xx;

    public float xy;

    public float xz;

    public float vx;

    public float vy;

    public float vz;

    public float rx;

    public float ry;

    public float rz;

    public float rw;

    public GameMovingObject(long id) {
        super(id);
    }

    public GameMovingObject(byte[] idbuf) {
        super(idbuf);
    }

    @Override
    public void writeStream(DataOutput out) throws IOException {
        super.writeStream(out);
        out.writeFloat(xx);
        out.writeFloat(xy);
        out.writeFloat(xz);
        out.writeFloat(vx);
        out.writeFloat(vy);
        out.writeFloat(vz);
        out.writeFloat(rx);
        out.writeFloat(ry);
        out.writeFloat(rz);
        out.writeFloat(rw);
    }

    @Override
    public void readStream(DataInput in) throws IOException {
        super.readStream(in);
        this.xx = in.readFloat();
        this.xy = in.readFloat();
        this.xz = in.readFloat();
        this.vx = in.readFloat();
        this.vy = in.readFloat();
        this.vz = in.readFloat();
        this.rx = in.readFloat();
        this.ry = in.readFloat();
        this.rz = in.readFloat();
        this.rw = in.readFloat();
    }

}

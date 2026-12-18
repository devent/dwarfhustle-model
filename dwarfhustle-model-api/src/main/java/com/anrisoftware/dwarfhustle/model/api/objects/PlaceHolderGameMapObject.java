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

import java.io.ObjectStreamException;

/**
 * Sentinel game object that callers may choose to use when a lookup has no
 * result. {@link ObjectsGetter} does not return this automatically; callers can
 * explicitly use {@code optional.orElse(PlaceHolderGameObject.INSTANCE)} when
 * working with {@link GameObject} values.
 * <p>
 * The public no-argument constructor is required by
 * {@link java.io.Externalizable}. Prefer the canonical {@link #INSTANCE} for
 * normal use.
 */
public class PlaceHolderGameMapObject extends GameMapObject {

    private static final long serialVersionUID = 1L;

    /**
     * Reserved object type for the placeholder sentinel.
     */
    public static final int OBJECT_TYPE = "dwarfhustle_PlaceHolderGameMapObject".hashCode();

    /**
     * The canonical placeholder instance.
     */
    public static final PlaceHolderGameMapObject INSTANCE = new PlaceHolderGameMapObject();

    /**
     * Required public no-argument constructor for {@link java.io.Externalizable}.
     */
    public PlaceHolderGameMapObject() {
        super(0L);
    }

    @Override
    public int getObjectType() {
        return OBJECT_TYPE;
    }

    /**
     * Preserve singleton identity when deserialized with Java serialization.
     */
    private Object readResolve() throws ObjectStreamException {
        return INSTANCE;
    }
}

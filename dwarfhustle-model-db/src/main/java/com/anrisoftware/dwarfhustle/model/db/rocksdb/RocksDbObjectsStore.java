/*
 * dwarfhustle-model-db - Manages the compile dependencies for the model.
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
package com.anrisoftware.dwarfhustle.model.db.rocksdb;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

import org.apache.fory.Fory;
import org.apache.fory.config.Language;
import org.rocksdb.Options;
import org.rocksdb.RocksDB;
import org.rocksdb.RocksDBException;
import org.rocksdb.WriteBatch;
import org.rocksdb.WriteOptions;

import com.anrisoftware.dwarfhustle.model.api.objects.GameObject;
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsGetter;
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsSetter;
import com.anrisoftware.dwarfhustle.model.db.fory.ForyClassRegistration;
import com.google.inject.assistedinject.Assisted;
import com.google.inject.assistedinject.AssistedInject;

import lombok.extern.slf4j.Slf4j;

/**
 * Persistent {@link ObjectsGetter}/{@link ObjectsSetter} backed by RocksDB.
 * <p>
 * Records are keyed by the pair {@code (object type, object id)}. Values are
 * Apache Fory serialized objects prefixed with a small format header. Use a
 * stable RocksDB directory and keep it open for the lifetime of the store. This
 * class does not provide a spatial index; add one separately if map-area
 * lookups are needed.
 * <p>
 * Fory instances are not shared across threads. RocksDB itself supports
 * concurrent use; the thread-local Fory instances avoid serializing all game
 * access behind a single lock.
 */
@Slf4j
public class RocksDbObjectsStore implements ObjectsGetter, ObjectsSetter, AutoCloseable {

    private static final int VALUE_MAGIC = 0x44484F42; // "DHOB"

    private static final byte VALUE_FORMAT_VERSION = 1;

    private static final int HEADER_SIZE = Integer.BYTES + Byte.BYTES;

    static {
        RocksDB.loadLibrary();
    }

    /**
     * Factory to create {@link RocksDbObjectsStore}.
     *
     * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
     */
    public interface RocksDbObjectsStoreFactory {

        RocksDbObjectsStore create(Path directory);

        RocksDbObjectsStore create(Path directory, boolean syncWrites);
    }

    private final Options options;

    private final WriteOptions writeOptions;

    private final RocksDB db;

    private final ThreadLocal<Fory> fory = ThreadLocal.withInitial(() -> {
        var fory = Fory.builder().withLanguage(Language.JAVA).build();
        return ForyClassRegistration.register(fory);
    });

    /**
     * Opens or creates a RocksDB store. Each write waits for the WAL to be
     * synchronized to storage; this favors durability over write throughput.
     *
     * @param directory database directory
     * @throws IOException if the directory cannot be prepared
     */
    @AssistedInject
    public RocksDbObjectsStore(@Assisted Path directory) throws IOException {
        this(directory, true);
    }

    /**
     * Opens or creates a RocksDB store.
     *
     * @param directory  database directory
     * @param syncWrites true to synchronize each write to storage; false for higher
     *                   throughput with the usual WAL durability
     * @throws IOException if the directory cannot be prepared
     */
    @SuppressWarnings("resource")
    @AssistedInject
    public RocksDbObjectsStore(@Assisted Path directory, @Assisted boolean syncWrites) throws IOException {
        Objects.requireNonNull(directory, "directory");
        Files.createDirectories(directory);
        this.options = new Options().setCreateIfMissing(true);
        this.writeOptions = new WriteOptions().setSync(syncWrites);
        try {
            this.db = RocksDB.open(options, directory.toAbsolutePath().toString());
        } catch (RocksDBException e) {
            writeOptions.close();
            options.close();
            throw new IOException("Could not open RocksDB at " + directory, e);
        }
    }

    @Override
    public <T extends GameObject> Optional<T> get(int type, long key) throws ObjectsGetterException {
        log.trace("get {}/{}", type, key);
        try {
            byte[] value = db.get(key(type, key));
            if (value == null) {
                return Optional.empty();
            }
            T object = decode(value);
            if (object.getObjectType() != type || object.getId() != key) {
                throw new IllegalStateException("Stored object identity does not match RocksDB key");
            }
            return Optional.of(object);
        } catch (RocksDBException | RuntimeException e) {
            if (e instanceof ObjectsGetterException getterException) {
                throw getterException;
            }
            throw new ObjectsGetterException("Could not read object type=" + type + ", id=" + key, e);
        }
    }

    @Override
    public void set(int type, GameObject object) throws ObjectsSetterException {
        Objects.requireNonNull(object, "object");
        checkType(type, object);
        log.trace("set {}/{}", object);
        try {
            db.put(writeOptions, key(type, object.getId()), encode(object));
        } catch (RocksDBException | RuntimeException e) {
            throw new ObjectsSetterException("Could not store object type=" + type + ", id=" + object.getId(), e);
        }
    }

    @Override
    public void set(int type, Iterable<GameObject> values) throws ObjectsSetterException {
        Objects.requireNonNull(values, "values");
        try (WriteBatch batch = new WriteBatch()) {
            for (GameObject object : values) {
                Objects.requireNonNull(object, "object in values");
                checkType(type, object);
                batch.put(key(type, object.getId()), encode(object));
            }
            db.write(writeOptions, batch);
        } catch (RocksDBException | RuntimeException e) {
            throw new ObjectsSetterException("Could not store object batch for type=" + type, e);
        }
    }

    @Override
    public void remove(int type, GameObject object) throws ObjectsSetterException {
        Objects.requireNonNull(object, "object");
        checkType(type, object);
        remove(type, object.getId());
    }

    @Override
    public void remove(int type, long id) throws ObjectsSetterException {
        try {
            db.delete(writeOptions, key(type, id));
        } catch (RocksDBException | RuntimeException e) {
            throw new ObjectsSetterException("Could not remove object type=" + type + ", id=" + id, e);
        }
    }

    private static void checkType(int type, GameObject object) {
        if (object.getObjectType() != type) {
            throw new IllegalArgumentException(
                    "Type argument " + type + " does not match object type " + object.getObjectType());
        }
    }

    private static byte[] key(int type, long id) {
        return ByteBuffer.allocate(Integer.BYTES + Long.BYTES).order(ByteOrder.BIG_ENDIAN).putInt(type).putLong(id)
                .array();
    }

    private byte[] encode(GameObject object) {
        byte[] serialized = fory.get().serialize(object);
        return ByteBuffer.allocate(HEADER_SIZE + serialized.length).order(ByteOrder.BIG_ENDIAN).putInt(VALUE_MAGIC)
                .put(VALUE_FORMAT_VERSION).put(serialized).array();
    }

    @SuppressWarnings("unchecked")
    private <T extends GameObject> T decode(byte[] value) {
        if (value.length < HEADER_SIZE) {
            throw new IllegalStateException("Stored object value is truncated");
        }
        ByteBuffer buffer = ByteBuffer.wrap(value).order(ByteOrder.BIG_ENDIAN);
        if (buffer.getInt() != VALUE_MAGIC || buffer.get() != VALUE_FORMAT_VERSION) {
            throw new IllegalStateException("Unknown or unsupported stored object format");
        }
        byte[] serialized = new byte[buffer.remaining()];
        buffer.get(serialized);
        Object decoded = fory.get().deserialize(serialized);
        if (!(decoded instanceof GameObject)) {
            throw new IllegalStateException("Stored value is not a GameObject");
        }
        return (T) decoded;
    }

    @Override
    public void close() {
        fory.remove();
        db.close();
        writeOptions.close();
        options.close();
    }
}

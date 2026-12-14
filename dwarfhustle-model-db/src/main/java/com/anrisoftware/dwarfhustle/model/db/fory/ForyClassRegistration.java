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
package com.anrisoftware.dwarfhustle.model.db.fory;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import org.apache.fory.Fory;

/**
 * Registers the classes listed in the {@code fory-classes.txt} classpath
 * resource with a Fory instance.
 */
public class ForyClassRegistration {

    public static final String RESOURCE_NAME = "fory-classes.txt";

    private ForyClassRegistration() {
    }

    public static Fory register(Fory fory) throws ForyClassRegistrationException {
        Objects.requireNonNull(fory, "fory");
        var classLoader = Thread.currentThread().getContextClassLoader();
        if (classLoader == null) {
            classLoader = ForyClassRegistration.class.getClassLoader();
        }
        try {
            register(fory, classLoader);
        } catch (ClassNotFoundException | IOException e) {
            throw new ForyClassRegistrationException("Error register classes for fory", e);
        }
        return fory;
    }

    private static void register(Fory fory, ClassLoader classLoader) throws IOException, ClassNotFoundException {
        var resource = classLoader.getResourceAsStream(RESOURCE_NAME);
        if (resource == null) {
            throw new FileNotFoundException("Classpath resource not found: " + RESOURCE_NAME);
        }
        try (var reader = new BufferedReader(new InputStreamReader(resource, StandardCharsets.UTF_8))) {
            Set<String> registered = new HashSet<>();
            String line;
            while ((line = reader.readLine()) != null) {
                var className = line.split("#", 2)[0].trim();
                if (!className.isEmpty() && registered.add(className)) {
                    fory.register(Class.forName(className, false, classLoader));
                }
            }
        }
    }
}

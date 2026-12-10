/*
 * dwarfhustle-model-generate-map - Manages the compile dependencies for the model.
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
package com.anrisoftware.dwarfhustle.model.terrainimage;

import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.MATERIALS_GASES_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.MATERIALS_LIQUIDS_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.MATERIALS_SOLIDS_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.MATERIAL_OXYGEN_NAME;

import java.io.IOException;
import java.net.URL;
import java.util.Map;

import com.anrisoftware.dwarfhustle.model.api.objects.GameBlockPos;
import com.anrisoftware.dwarfhustle.model.api.objects.GameMap;
import com.anrisoftware.dwarfhustle.model.api.objects.MapBlock;
import com.anrisoftware.dwarfhustle.model.api.objects.MapChunk;
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsGetter;
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsSetter;
import com.anrisoftware.dwarfhustle.model.db.api.MapChunksStorage;
import com.anrisoftware.dwarfhustle.model.knowledge.evrete.TerrainKnowledge;
import com.google.inject.assistedinject.Assisted;

import groovy.lang.GroovyShell;
import jakarta.inject.Inject;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;

/**
 * Imports a map from an image file into a {@link GameMap}.
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@Slf4j
public class TerrainImageCreateMap {

    public interface TerrainImageCreateMapFactory {
        TerrainImageCreateMap create(ObjectsGetter getter, ObjectsSetter setter, MapChunksStorage storage,
                TerrainKnowledge terrainKnowledge);
    }

    private static final Map<Integer, Integer> terrainImageMapping;

    static {
        terrainImageMapping = loadTerrainImageMapping();
    }

    @SuppressWarnings("unchecked")
    @SneakyThrows
    private static Map<Integer, Integer> loadTerrainImageMapping() {
        var script = new GroovyShell()
                .parse(TerrainImageCreateMap.class.getResource("TerrainImageMapping.groovy").toURI());
        return (Map<Integer, Integer>) script.run();
    }

    /* Kept in the assisted factory signature for existing injector/caller compatibility. */
    @Inject
    @Assisted
    private ObjectsGetter getter;

    @Inject
    @Assisted
    private MapChunksStorage storage;

    @Inject
    @Assisted
    private TerrainKnowledge terrainKnowledge;

    @Inject
    @Assisted
    private ObjectsSetter setter;

    private int[][][] terrain;
    private int chunksCount;
    private int blocksCount;
    private GameMap gameMap;

    public void startImport(URL url, TerrainLoadImage image, GameMap gameMap) throws IOException {
        startImport0(url, image, gameMap, false);
    }

    public void startImportMapping(URL url, TerrainLoadImage image, GameMap gameMap) throws IOException {
        startImport0(url, image, gameMap, true);
    }

    private void startImport0(URL url, TerrainLoadImage image, GameMap gameMap, boolean useMapping) throws IOException {
        this.terrain = image.load(url);
        this.gameMap = gameMap;
        this.chunksCount = 0;
        this.blocksCount = 0;

        final int width = gameMap.getWidth();
        final int height = gameMap.getHeight();
        final int depth = gameMap.getDepth();

        // The new map representation uses fixed 16x16x16 chunks. Fill one chunk
        // at a time, then compress it before moving on so the importer doesn't
        // retain every decompressed chunk simultaneously.
        for (int z0 = 0; z0 < depth; z0 += MapChunk.SIZE_Z) {
            for (int y0 = 0; y0 < height; y0 += MapChunk.SIZE_Y) {
                for (int x0 = 0; x0 < width; x0 += MapChunk.SIZE_X) {
                    createChunk(x0, y0, z0, width, height, depth, useMapping);
                }
            }
        }

        gameMap.deactivateChunks();
        log.debug("startImport done chunks {} blocks {}", chunksCount, blocksCount);
    }

    private void createChunk(int x0, int y0, int z0, int width, int height, int depth, boolean useMapping) {
        final MapChunk chunk = new MapChunk(new GameBlockPos(x0, y0, z0));
        final int xEnd = Math.min(x0 + MapChunk.SIZE_X, width);
        final int yEnd = Math.min(y0 + MapChunk.SIZE_Y, height);
        final int zEnd = Math.min(z0 + MapChunk.SIZE_Z, depth);

        for (int z = z0; z < zEnd; z++) {
            for (int y = y0; y < yEnd; y++) {
                for (int x = x0; x < xEnd; x++) {
                    final int imageValue = terrain[z][y][x];
                    final int material = useMapping ? terrainImageMapping.get(imageValue) : imageValue;
                    final MapBlock block = new MapBlock(chunk.parent, new GameBlockPos(x, y, z));
                    updateMaterialBlock(block, material);
                    chunk.setBlock(x - x0, y - y0, z - z0, block);
                    blocksCount++;
                }
            }
        }

        chunk.deactivate();
        gameMap.addChunk(chunk);
        chunksCount++;
    }

    private void updateMaterialBlock(MapBlock block, int material) {
        block.material = material == 0 ? terrainKnowledge.getMaterials(MATERIAL_OXYGEN_NAME).getFirst() : material;
        if (isMaterialGas(block.material)) {
            block.setEmpty(true);
        } else if (isMaterialLiquid(block.material)) {
            block.setLiquid(true);
        } else if (isMaterialSolid(block.material)) {
            block.setFilled(true);
        }
    }

    public boolean isMaterialGas(int material) {
        return terrainKnowledge.getMaterials(MATERIALS_GASES_NAME).contains(material);
    }

    public boolean isMaterialLiquid(int material) {
        return terrainKnowledge.getMaterials(MATERIALS_LIQUIDS_NAME).contains(material);
    }

    public boolean isMaterialSolid(int material) {
        return terrainKnowledge.getMaterials(MATERIALS_SOLIDS_NAME).contains(material);
    }
}

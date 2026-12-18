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
import java.util.NoSuchElementException;
import java.util.concurrent.ForkJoinPool;

import org.evrete.api.Knowledge;

import com.anrisoftware.dwarfhustle.model.api.objects.GameBlockPos;
import com.anrisoftware.dwarfhustle.model.api.objects.GameMap;
import com.anrisoftware.dwarfhustle.model.api.objects.MapBlock;
import com.anrisoftware.dwarfhustle.model.api.objects.MapChunk;
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsGetter;
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsSetter;
import com.anrisoftware.dwarfhustle.model.knowledge.evrete.BlockFact;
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
        TerrainImageCreateMap create(ObjectsGetter getter, ObjectsSetter setter, TerrainKnowledge terrainKnowledge);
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

    @Inject
    @Assisted
    private TerrainKnowledge terrainKnowledge;

    public GameMap startImport(URL url, TerrainLoadImage image, GameMap gm) throws IOException {
        return startImport0(url, image, gm, false);
    }

    public GameMap startImportMapping(URL url, TerrainLoadImage image, GameMap gm) throws IOException {
        return startImport0(url, image, gm, true);
    }

    private GameMap startImport0(URL url, TerrainLoadImage image, GameMap gm, boolean useMapping) throws IOException {
        var terrain = image.load(url);
        final int width = gm.getWidth();
        final int height = gm.getHeight();
        final int depth = gm.getDepth();
        for (int z0 = 0; z0 < depth; z0 += MapChunk.SIZE_Z) {
            for (int y0 = 0; y0 < height; y0 += MapChunk.SIZE_Y) {
                for (int x0 = 0; x0 < width; x0 += MapChunk.SIZE_X) {
                    createChunk(terrain, gm, x0, y0, z0, width, height, depth, useMapping);
                }
            }
        }
        var session = terrainKnowledge.createKnowledgeService();
        var terrainBlockMaterialRules = terrainKnowledge.createTerrainUpdateRulesKnowledge(session);
        gm.prepareCaches();
        updateTerrainBlocks(terrainBlockMaterialRules, gm);
        gm.deactivateChunks();
        log.debug("startImport done chunks for {}", url);
        return gm;
    }

    private void createChunk(int[][][] terrain, GameMap gm, int x0, int y0, int z0, int width, int height, int depth,
            boolean useMapping) {
        final MapChunk chunk = new MapChunk(new GameBlockPos(x0, y0, z0));
        final int xEnd = Math.min(x0 + MapChunk.SIZE_X, width);
        final int yEnd = Math.min(y0 + MapChunk.SIZE_Y, height);
        final int zEnd = Math.min(z0 + MapChunk.SIZE_Z, depth);
        for (int z = z0; z < zEnd; z++) {
            for (int y = y0; y < yEnd; y++) {
                for (int x = x0; x < xEnd; x++) {
                    int material = terrain[z][y][x];
                    if (useMapping) {
                        material = mapTerrain(material);
                    }
                    final MapBlock block = new MapBlock(new GameBlockPos(x, y, z));
                    updateMaterialBlock(block, material);
                    chunk.setBlock(x - x0, y - y0, z - z0, block);
                }
            }
        }
        chunk.deactivate();
        gm.addChunk(chunk);
    }

    private int mapTerrain(int material) {
        Integer mapped = terrainImageMapping.get(material);
        if (mapped == null) {
            throw new NoSuchElementException("The image value " + material + " not found in terrain image mapping.");
        } else {
            material = mapped;
        }
        return material;
    }

    private void updateTerrainBlocks(Knowledge knowledge, GameMap gm) {
        var pool = new ForkJoinPool(4);
        try {
            pool.submit(
                    () -> gm.getChunks().parallelStream().forEach(chunk -> updateTerrainBlocks(knowledge, gm, chunk)))
                    .get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted while updating terrain chunks", e);
        } catch (java.util.concurrent.ExecutionException e) {
            throw new RuntimeException("Failed to update terrain chunks", e.getCause());
        } finally {
            pool.shutdown();
            pool.close();
        }
    }

    private void updateTerrainBlocks(Knowledge knowledge, GameMap gm, MapChunk chunk) {
        var session = knowledge.newStatelessSession();
        var pos = chunk.getPos();
        int xEnd = Math.min(pos.x + MapChunk.SIZE_X, gm.getWidth());
        int yEnd = Math.min(pos.y + MapChunk.SIZE_Y, gm.getHeight());
        int zEnd = Math.min(pos.z + MapChunk.SIZE_Z, gm.getDepth());
        for (int z = pos.z; z < zEnd; z++) {
            for (int y = pos.y; y < yEnd; y++) {
                for (int x = pos.x; x < xEnd; x++) {
                    session.insert(new BlockFact(gm, x, y, z));
                }
            }
        }
        session.fire();
    }

    private void updateMaterialBlock(MapBlock block, int material) {
        block.material = material == 0 ? getOxygenMaterial() : material;
        if (isMaterialGas(block.material)) {
            block.setEmpty(true);
        } else if (isMaterialLiquid(block.material)) {
            block.setLiquid(true);
        } else if (isMaterialSolid(block.material)) {
            block.setFilled(true);
        }
    }

    private int getOxygenMaterial() {
        return terrainKnowledge.getMaterials(MATERIAL_OXYGEN_NAME).getFirst();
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

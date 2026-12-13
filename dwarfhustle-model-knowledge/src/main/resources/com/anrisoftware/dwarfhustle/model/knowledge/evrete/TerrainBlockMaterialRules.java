package com.anrisoftware.dwarfhustle.model.knowledge.evrete;

import org.evrete.api.RhsContext;
import org.evrete.dsl.annotation.Rule;
import org.evrete.dsl.annotation.Where;

/**
 * Rules to run on a new map.
 *
 * <ul>
 * <li>sets the material of blocks;
 * </ul>
 */
public class TerrainBlockMaterialRules extends AbstractTerrainRules {

    //
    // Set block material.
    //

    @Rule(salience = 1000000)
    @Where("$f.getTerrain() == 0 && $f.getMaterial() == -1")
    public void material_empty_set_oxygen(BlockFact $f, RhsContext ctx) {
        $f.setMaterial(materialOxygen);
    }

    @Rule(salience = 1000000)
    @Where("$f.getTerrain() > 0 && $f.getMaterial() == -1")
    public void material_set_rid(BlockFact $f, RhsContext ctx) {
        $f.setMaterial($f.getMaterial());
    }

}

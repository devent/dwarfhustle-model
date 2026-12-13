package com.anrisoftware.dwarfhustle.model.knowledge.evrete;

import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlockFlags.EMPTY;
import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlockFlags.FILLED;
import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlockFlags.LIQUID;

import org.evrete.api.RhsContext;
import org.evrete.dsl.annotation.MethodPredicate;
import org.evrete.dsl.annotation.Rule;
import org.evrete.dsl.annotation.Where;

/**
 * Rules to run on a new map.
 *
 * <ul>
 * <li>sets filled, empty and liquid type of the block based on the material.
 * </ul>
 */
public class TerrainBlockKindRules extends AbstractTerrainRules {

    //
    // Set block properties.
    //

    @Rule
    @Where(value = "$f.getProp() == 0", methods = { @MethodPredicate(method = "material_gas_test", args = { "$f" }) })
    public void material_gases_set_empty(BlockFact $f, RhsContext ctx) {
        $f.addProp(EMPTY);
    }

    @Rule
    @Where(value = "$f.getProp() == 0", methods = { @MethodPredicate(method = "material_solid_test", args = { "$f" }) })
    public void material_solids_set_filled(BlockFact $f, RhsContext ctx) {
        $f.addProp(FILLED);
    }

    @Rule
    @Where(value = "$f.getProp() == 0", methods = {
            @MethodPredicate(method = "material_liquid_test", args = { "$f" }) })
    public void material_liquids_set_liquid(BlockFact $f, RhsContext ctx) {
        $f.addProp(LIQUID);
    }

    public boolean material_gas_test(BlockFact f) {
        return gases.contains(f.getMaterial());
    }

    public boolean material_liquid_test(BlockFact f) {
        return liquids.contains(f.getMaterial());
    }

    public boolean material_solid_test(BlockFact f) {
        return solids.contains(f.getMaterial());
    }

}

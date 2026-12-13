package com.anrisoftware.dwarfhustle.model.knowledge.evrete;

import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlockFlags.EMPTY;
import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlockFlags.FILLED;
import static com.anrisoftware.dwarfhustle.model.knowledge.evrete.VegetationKnowledgeObjects.OBJECT_TREE_BRANCH_NAME;

import org.evrete.api.RhsContext;
import org.evrete.dsl.annotation.Rule;
import org.evrete.dsl.annotation.Where;

/**
 * Replaces the tree sampling.
 */
public class TreeSaplingRules extends AbstractTerrainRules {

    //
    // Set block properties.
    //

    @Rule(salience = 1000000)
    @Where(value = { "$f.v.growthStep == 0", "$f.onVegetationBlock && $f.isProp(EMPTY)" })
    public void step_1_branch_pos(VegetationBlockFact $f, RhsContext ctx) {
        System.out.println("PineRules.step_1_branch_pos()"); // TODO
        $f.setChanged();
        $f.setObject(OBJECT_TREE_BRANCH_NAME);
        $f.removeProp(EMPTY);
        $f.addProp(FILLED);
    }

}

package com.anrisoftware.dwarfhustle.model.knowledge.evrete;

import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.MATERIALS_GASES_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.MATERIALS_LIQUIDS_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.MATERIALS_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.MATERIALS_SOLIDS_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.MATERIAL_OXYGEN_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECTS_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_BLOCK_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_CORNER_NE_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_CORNER_NW_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_CORNER_SE_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_CORNER_SW_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_EDGE_IN_NE_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_EDGE_IN_NW_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_EDGE_IN_SE_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_EDGE_IN_SW_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_EDGE_OUT_NE_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_EDGE_OUT_NW_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_EDGE_OUT_SE_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_EDGE_OUT_SW_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_PERP_E_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_PERP_N_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_PERP_S_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_PERP_W_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_SINGLE_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_TRI_E_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_TRI_N_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_TRI_S_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_TRI_W_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_TWO_NE_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_RAMP_TWO_SE_NAME;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges.OBJECT_WATER_NAME;

import org.eclipse.collections.api.list.primitive.MutableIntList;
import org.eclipse.collections.api.map.primitive.MutableIntIntMap;
import org.eclipse.collections.api.map.primitive.MutableIntObjectMap;
import org.evrete.api.events.SessionFireEvent;
import org.evrete.dsl.annotation.EventSubscription;

/**
 * Setups the IDs of the materials and objects.
 */
public class AbstractTerrainRules {

    int materialOxygen;

    MutableIntList solids;

    MutableIntList liquids;

    MutableIntList gases;

    MutableIntIntMap objects;

    int block;

    int water;

    int ramp_tri_n;

    int ramp_tri_e;

    int ramp_tri_s;

    int ramp_tri_w;

    int ramp_single;

    int ramp_perp_n;

    int ramp_perp_e;

    int ramp_perp_s;

    int ramp_perp_w;

    int ramp_edge_in_ne;

    int ramp_edge_in_nw;

    int ramp_edge_in_se;

    int ramp_edge_in_sw;

    int ramp_edge_out_ne;

    int ramp_edge_out_nw;

    int ramp_edge_out_se;

    int ramp_edge_out_sw;

    int ramp_corner_ne;

    int ramp_corner_nw;

    int ramp_corner_se;

    int ramp_corner_sw;

    int ramp_two_ne;

    int ramp_two_se;

    @EventSubscription
    public void onSessionFire(SessionFireEvent event) {
        MutableIntObjectMap<MutableIntList> materials = event.getSession().get(MATERIALS_NAME);
        this.materialOxygen = materials.get(MATERIAL_OXYGEN_NAME).get(0);
        this.solids = materials.get(MATERIALS_SOLIDS_NAME);
        this.liquids = materials.get(MATERIALS_LIQUIDS_NAME);
        this.gases = materials.get(MATERIALS_GASES_NAME);
        this.objects = event.getSession().get(OBJECTS_NAME);
        this.block = objects.get(OBJECT_BLOCK_NAME);
        this.water = objects.get(OBJECT_WATER_NAME);
        this.ramp_tri_n = objects.get(OBJECT_RAMP_TRI_N_NAME);
        this.ramp_tri_e = objects.get(OBJECT_RAMP_TRI_E_NAME);
        this.ramp_tri_s = objects.get(OBJECT_RAMP_TRI_S_NAME);
        this.ramp_tri_w = objects.get(OBJECT_RAMP_TRI_W_NAME);
        this.ramp_single = objects.get(OBJECT_RAMP_SINGLE_NAME);
        this.ramp_perp_n = objects.get(OBJECT_RAMP_PERP_N_NAME);
        this.ramp_perp_e = objects.get(OBJECT_RAMP_PERP_E_NAME);
        this.ramp_perp_s = objects.get(OBJECT_RAMP_PERP_S_NAME);
        this.ramp_perp_w = objects.get(OBJECT_RAMP_PERP_W_NAME);
        this.ramp_edge_in_ne = objects.get(OBJECT_RAMP_EDGE_IN_NE_NAME);
        this.ramp_edge_in_nw = objects.get(OBJECT_RAMP_EDGE_IN_NW_NAME);
        this.ramp_edge_in_se = objects.get(OBJECT_RAMP_EDGE_IN_SE_NAME);
        this.ramp_edge_in_sw = objects.get(OBJECT_RAMP_EDGE_IN_SW_NAME);
        this.ramp_edge_out_ne = objects.get(OBJECT_RAMP_EDGE_OUT_NE_NAME);
        this.ramp_edge_out_nw = objects.get(OBJECT_RAMP_EDGE_OUT_NW_NAME);
        this.ramp_edge_out_se = objects.get(OBJECT_RAMP_EDGE_OUT_SE_NAME);
        this.ramp_edge_out_sw = objects.get(OBJECT_RAMP_EDGE_OUT_SW_NAME);
        this.ramp_corner_ne = objects.get(OBJECT_RAMP_CORNER_NE_NAME);
        this.ramp_corner_nw = objects.get(OBJECT_RAMP_CORNER_NW_NAME);
        this.ramp_corner_se = objects.get(OBJECT_RAMP_CORNER_SE_NAME);
        this.ramp_corner_sw = objects.get(OBJECT_RAMP_CORNER_SW_NAME);
        this.ramp_two_ne = objects.get(OBJECT_RAMP_TWO_NE_NAME);
        this.ramp_two_se = objects.get(OBJECT_RAMP_TWO_SE_NAME);
    }

}

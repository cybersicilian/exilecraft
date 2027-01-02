package com.cybersicilian.exile_core.multiblock.form;

import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** New construction only. Recognition, inspection, service and salvage of
 * existing builds continue through the complete historical drawing catalog.
 * Source: tools/multiblocks/frame_benefits.json (MF-BENEFIT-239). */
final class FrameBenefits {
    private FrameBenefits() {}
    private static final Set<String> STRUCTURAL=Set.of(
            "exile_core:abattoir",
            "exile_core:biogas_digester",
            "exile_core:catalytic_plant",
            "exile_core:cloning_vat",
            "exile_core:deep_bore",
            "exile_core:dissolving_plant",
            "exile_core:escapement_mill_works",
            "exile_core:evaporation_tower_4",
            "exile_core:evaporation_tower_6",
            "exile_core:evaporation_tower_8",
            "exile_core:field_gantry_13",
            "exile_core:field_gantry_5",
            "exile_core:field_gantry_9",
            "exile_core:fusion_reactor",
            "exile_core:gas_wash_plant",
            "exile_core:glazing_lehr",
            "exile_core:grand_assembly",
            "exile_core:latex_works",
            "exile_core:lumber_factory",
            "exile_core:machine_shop",
            "exile_core:milking_parlour",
            "exile_core:power_loom",
            "exile_core:reclaimer",
            "exile_core:sintering_furnace",
            "exile_core:stoneworks_yard",
            "exile_core:trip_hammer_forge");
    private static final Set<String> EXTERNAL=Set.of(
            "celestech:cryogenizer",
            "celestech:dwarf_reactor",
            "celestech:forge_core",
            "celestech:gas_centrifuge",
            "celestech:launch_platform",
            "celestech:magnetic_rolling_mill",
            "celestech:pem_electrolyzer",
            "celestech:plasma_arc_furnace",
            "celestech:rocket_shipyard",
            "celestech:stellar_fabricator",
            "celestech:supernova_chamber",
            "exile_core:clean_room",
            "exile_core:greenhouse",
            "exile_core:grow_room",
            "hbm:rbmk",
            "oritech:accelerator_controller",
            "oritech:assembler_block",
            "oritech:centrifuge_block",
            "oritech:cooler_block",
            "oritech:deep_drill_block",
            "oritech:reactor_controller",
            "oritech:refinery_block",
            "oritech:tainted_refinery_block");

    // The two new basin sizes are additions outside the 239-family legacy cohort.
    static boolean structural(ResourceLocation drawing) {
        return STRUCTURAL.contains(drawing.toString()) ||
                com.cybersicilian.exile_core.power.mill.MillstoneBasin.ID.equals(drawing) ||
                com.cybersicilian.exile_core.power.mill.MillstoneBasin.WIDE.equals(drawing);
    }
    static boolean external(String family) { return EXTERNAL.contains(family); }
}

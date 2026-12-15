package com.cybersicilian.exile_core.compat.voltaic;

import com.cybersicilian.exile_core.contamination.LandContamination;
import net.minecraft.world.level.block.entity.BlockEntity;
import voltaic.prefab.properties.variant.AbstractProperty;
import voltaic.prefab.tile.GenericTile;

/**
 * Whether a Voltaic machine is running, from its own {@value #ACTIVE} property (Nuclear Science's fallout scrubber sets
 * it while it has power, water or foam, and no redstone stop). A washer machine in {@code #exile_core:contamination/washers}
 * washes its chunk only while running (#2889: "decontaminate an area on power"); a Voltaic tile without the property
 * is never called idle.
 */
final class VoltaicActivity {
    static final String ACTIVE = "active";

    private VoltaicActivity() {}

    static void register() {
        LandContamination.washerIdle(VoltaicActivity::idle);
    }

    /** True for a Voltaic tile whose {@value #ACTIVE} property is false. */
    static boolean idle(BlockEntity be) {
        if (!(be instanceof GenericTile tile)) return false;
        for (AbstractProperty<?, ?> p : tile.getPropertyManager().getProperties()) {
            if (ACTIVE.equals(p.getName())) return Boolean.FALSE.equals(p.getValue());
        }
        return false;
    }
}

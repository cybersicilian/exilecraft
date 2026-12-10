package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.mossback.MossbackPlate;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/** Dissonant's rolling plate ({@code geo/entity/mossback_plate.geo.json}; rig {@code boss_drafts/rolling_plate_rig.py}). */
public class MossbackPlateGeoModel extends DefaultedEntityGeoModel<MossbackPlate> {
    public MossbackPlateGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "mossback_plate"));
    }
}

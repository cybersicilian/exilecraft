package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.hollowstar.HoardStarEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/** A loose star of the Hollow Star's hoard ({@code geo/entity/hoard_star.geo.json}, clips {@code star_spin}, {@code star_free}). */
public class HoardStarGeoModel extends DefaultedEntityGeoModel<HoardStarEntity> {
    public HoardStarGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "hoard_star"));
    }
}

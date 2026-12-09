package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.thrummother.GuardDroneEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/** The Thrummother's guard drone ({@code geo/entity/thrummother_drone.geo.json}, 04-thrummother.md § Model). */
public class GuardDroneGeoModel extends DefaultedEntityGeoModel<GuardDroneEntity> {
    public GuardDroneGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "thrummother_drone"), false);
    }
}

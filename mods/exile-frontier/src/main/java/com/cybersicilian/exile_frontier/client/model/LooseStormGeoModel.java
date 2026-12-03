package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.LooseStormEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Gale Orrery's storm, loose ({@code geo/entity/loose_storm.geo.json}, built by
 * {@code tools/textures/boss_drafts/gale_orrery_rig.py}): its forks of lightning show as a strike lands and flicker
 * while one gathers ({@link LooseStormEntity#flashing}).
 */
public class LooseStormGeoModel extends DefaultedEntityGeoModel<LooseStormEntity> {
    public LooseStormGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "loose_storm"));
    }

    @Override
    public void setCustomAnimations(LooseStormEntity storm, long instanceId, AnimationState<LooseStormEntity> state) {
        super.setCustomAnimations(storm, instanceId, state);
        getBone("lightning").ifPresent(b -> b.setHidden(!storm.flashing()));
    }
}

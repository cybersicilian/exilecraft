package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.LooseStormEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Gale Orrery's storm, loose ({@code geo/entity/loose_storm.geo.json}, built by
 * {@code tools/textures/boss_drafts/loose_storm.py}): its forks of lightning show as a strike lands and flicker
 * while one gathers ({@link LooseStormEntity#flashing}). Its crackle clip runs crawlers along its belly and flicks
 * out of its flanks; half of them, until a strike gathers and they all go ({@link LooseStormEntity#gathering}).
 */
public class LooseStormGeoModel extends DefaultedEntityGeoModel<LooseStormEntity> {
    public LooseStormGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "loose_storm"));
    }

    /** The crawlers along its belly ({@code crawl_N_M}) and the flicks out of its flanks ({@code flick_N}). */
    private static final int CRAWLERS = 4;
    private static final int CRAWL_STEPS = 7;
    private static final int FLICKS = 6;

    @Override
    public void setCustomAnimations(LooseStormEntity storm, long instanceId, AnimationState<LooseStormEntity> state) {
        super.setCustomAnimations(storm, instanceId, state);
        getBone("lightning").ifPresent(b -> b.setHidden(!storm.flashing()));
        // Set both ways every frame: the model's bones are shared by every storm drawn.
        boolean all = storm.gathering();
        for (int i = 0; i < CRAWLERS; i++) {
            boolean dark = !all && i >= CRAWLERS / 2;
            for (int j = 0; j < CRAWL_STEPS; j++) {
                getBone("crawl_" + i + "_" + j).ifPresent(b -> b.setHidden(dark));
            }
        }
        for (int i = 0; i < FLICKS; i++) {
            boolean dark = !all && i >= FLICKS / 2;
            getBone("flick_" + i).ifPresent(b -> b.setHidden(dark));
        }
    }
}

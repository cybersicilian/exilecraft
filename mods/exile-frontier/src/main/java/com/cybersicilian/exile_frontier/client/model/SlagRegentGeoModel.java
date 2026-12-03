package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.SlagRegentEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Slag Regent's GeckoLib model ({@code geo/entity/slag_regent.geo.json}, built by {@code tools/textures/bosses.py}).
 * Its head follows its gaze. Each crown flue shows its molten mouth while it draws and its damper while it is choked,
 * eased as the entity eases the flaps ({@link SlagRegentEntity#flap}), so a choke reads on the crown the moment the
 * court's dampers shut. Broken parts show through {@link BossWear}.
 */
public class SlagRegentGeoModel extends DefaultedEntityGeoModel<SlagRegentEntity> {
    /** Flap index (outer 0-3, centre 4) to flue bone. */
    private static final String[] FLUES = {"flue_1", "flue_2", "flue_3", "flue_4", "flue_centre"};
    private static final String[] ZONES = {"plate_chest", "plate_back", "plate_left", "plate_right", "maul", "ladle"};

    public SlagRegentGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "slag_regent"), true);
    }

    @Override
    public void setCustomAnimations(SlagRegentEntity regent, long instanceId, AnimationState<SlagRegentEntity> state) {
        super.setCustomAnimations(regent, instanceId, state);
        float partial = state.getPartialTick();
        for (int i = 0; i < FLUES.length; i++) {
            float open = regent.flap(i, partial);
            getBone(FLUES[i] + "_lit").ifPresent(b -> b.setHidden(open < 0.35F));
            getBone(FLUES[i] + "_shut").ifPresent(b -> {
                b.setHidden(open > 0.95F);
                b.setRotX(b.getInitialSnapshot().getRotX() - open * 1.6F);   // the damper swings up off the mouth as it opens
            });
        }
        BossWear.apply(this, regent.parts(), ZONES);
    }
}

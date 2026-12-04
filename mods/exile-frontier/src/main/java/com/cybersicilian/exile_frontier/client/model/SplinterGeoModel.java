package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * A splinter of the Splinter Matriarch (#2047), drawn from the splinterling's model as her plan has it: its body and
 * head without legs or back crystal, round the tall {@code shard} bone, which turns slowly and bobs as it goes. The
 * same geometry and sheet, so the splinters read as hers and as her brood's kin.
 */
public class SplinterGeoModel extends DefaultedEntityGeoModel<SplinterEntity> {
    private static final String[] HIDDEN = {"crystal", "leg_l1", "leg_l2", "leg_l3", "leg_l4", "leg_r1", "leg_r2", "leg_r3",
            "leg_r4"};

    public SplinterGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "splinterling"));
    }

    @Override
    public void setCustomAnimations(SplinterEntity it, long instanceId, AnimationState<SplinterEntity> state) {
        super.setCustomAnimations(it, instanceId, state);
        for (String bone : HIDDEN) getBone(bone).ifPresent(b -> b.setHidden(true));
        float t = (float) state.getAnimationTick() + it.getId() * 7.0F; // each its own phase
        getBone("shard").ifPresent(b -> {
            b.setHidden(false);
            b.setRotY(t * 0.08F);
        });
        getBone("body").ifPresent(b -> b.setPosY(1.0F + (float) Math.sin(t * 0.25F) * 0.6F));
    }
}

package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterlingEntity;
import com.cybersicilian.exile_frontier.client.legs.Gait;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * A splinterling's GeckoLib model ({@code geo/entity/splinterling.geo.json}, from the Matriarch's rig). A leg taken
 * off or its crystal popped hides by {@link BossWear}. The {@code shard} bone is the phase-two fragment's crystal
 * (#2047), not drawn on a splinterling.
 *
 * <p>Its feet plant as the Matriarch's do ({@link Gait}, #2060), on the floor and on the wall it climbs (its body lies
 * flat to the wall, {@code SplinterlingEntity}'s {@code BodyTurn}). Its legs are one bone each, 6 px sticks, so they
 * are aimed at their feet rather than bent; at cat size the stride is short and the steps quick. They let go to the
 * clips in the air (a fall, a leap) and as it dies.
 */
public class SplinterlingGeoModel extends DefaultedEntityGeoModel<SplinterlingEntity> {
    private static final Gait.Legs LEGS = new Gait.Legs(
            List.of("leg_l1", "leg_l2", "leg_l3", "leg_l4", "leg_r1", "leg_r2", "leg_r3", "leg_r4"),
            Set.of("leg_l1", "leg_r2", "leg_l3", "leg_r4"), "body", 6.0F, 0.25, 2, 0.08);

    public SplinterlingGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "splinterling"));
    }

    @Override
    public void setCustomAnimations(SplinterlingEntity it, long instanceId, AnimationState<SplinterlingEntity> state) {
        super.setCustomAnimations(it, instanceId, state);
        getBone("shard").ifPresent(b -> b.setHidden(true));
        BossWear.apply(this, it.parts());
        boolean onFeet = it.deathTime == 0 && (it.onGround() || it.onClimbable());
        Gait.pose(this, it, state.getPartialTick(), LEGS, onFeet ? 1.0F : 0.0F);
    }
}

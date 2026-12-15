package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarEntity;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarRig;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarRig.Force;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Hollow Star's GeckoLib model ({@code geo/entity/hollow_star.geo.json} at scale 2, its animations, its skin and
 * {@code hollow_star_glowmask.png}: the seams, the emblems' light, the slits, the heart and the rays). The shell turns
 * here, not in a clip: 90 degrees a quarter turn, eased over the turn's ticks from its synced start, on top of whatever
 * the action clip shakes, and each face sits in the seat the key order gives it. Only the awake face's emblem burns full; the others smoulder. Popped plates and dark emblems
 * hide through {@link BossWear}. Once the faces are open as blocks ({@code open() == 2}) the faces hide.
 */
public class HollowStarGeoModel extends DefaultedEntityGeoModel<HollowStarEntity> implements BossGeoRenderer.GlowStrength {
    private Force awake = Force.MOTION;
    private float lit = 1.0F;

    public HollowStarGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "hollow_star"), false);
    }

    @Override
    public void setCustomAnimations(HollowStarEntity star, long instanceId, AnimationState<HollowStarEntity> state) {
        super.setCustomAnimations(star, instanceId, state);
        BossWear.apply(this, star.parts());
        float partial = state.getPartialTick();
        float since = (star.tickCount + partial - star.turnStart()) / star.turnTicks();
        float ease = since >= 1.0F ? 1.0F : since <= 0.0F ? 0.0F : since * since * (3.0F - 2.0F * since);
        float turns = star.facing() - 1 + ease;
        // One seat round the shell is the second face's own rest yaw, whichever way the model was built: the shell
        // turns back by it each quarter, so the next seat comes to the front; and each force's face sits in the seat
        // the key order gives it (#3200). The server turns the hitboxes the same way (HollowStarRig.solve).
        float seat = getBone(Force.HEAT.face() + "_turn").map(b -> b.getInitialSnapshot().getRotY()).orElse(Mth.HALF_PI);
        getBone(HollowStarRig.SHELL).ifPresent(b -> b.setRotY(b.getRotY() - turns * seat));
        for (Force f : Force.values()) {
            int moved = star.slot(f) - f.ordinal();
            if (moved != 0) getBone(f.face() + "_turn").ifPresent(b -> b.setRotY(b.getRotY() + moved * seat));
        }
        awake = star.awake();
        boolean petals = star.open() >= 2;
        for (Force f : Force.values()) getBone(f.face()).ifPresent(b -> b.setHidden(petals));
        lit = star.deathTime > 0
                ? Mth.clamp(1.0F - (star.deathTime + partial) / HollowStarRig.DEATH_TICKS, 0.0F, 1.0F) : 1.0F;
    }

    @Override
    public float glow(GeoBone bone) {
        String name = bone.getName();
        if (name.equals("root")) return lit;
        for (Force f : Force.values()) {
            if (name.equals(f.lit())) return (f == awake ? 1.0F : 0.35F) * lit;
        }
        return -1.0F; // every other glow rides on its parent's
    }
}

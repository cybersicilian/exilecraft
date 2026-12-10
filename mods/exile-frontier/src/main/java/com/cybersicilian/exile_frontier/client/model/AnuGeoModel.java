package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.anu.AnuEntity;
import com.cybersicilian.exile_frontier.boss.parts.Parted;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * Anu's GeckoLib model ({@code geo/entity/anu.geo.json}, its {@code anu.animation.json} and its skin and
 * {@code anu_glowmask.png}: the eye slits, the heart's light and the face's eyes). The beam's lean is no clip: each
 * frame it turns the beam by the synced lean ({@link #LEAN_DEGREES} at full) and the chains the other way, so the pans
 * hang plumb and the heavy one sinks; once the heart has been moved to the other pan (Swapped Weights, Hollow's
 * counter) the beam is drawn turned round. The heart's light beats faster as he weakens; over his death clip every
 * light goes out. Broken parts show through {@link BossWear}: the mask gone to the face, a tusk snapped, the left arm
 * torn to its stump.
 */
public class AnuGeoModel extends DefaultedEntityGeoModel<AnuEntity> implements BossGeoRenderer.GlowStrength {
    /** The beam's tilt at full lean. */
    static final float LEAN_DEGREES = 22.0F;
    private static final float DEATH_TICKS = 120.0F;

    private float lit = 1.0F;
    private float beat = 1.0F;

    public AnuGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "anu"), false);
    }

    @Override
    public void setCustomAnimations(AnuEntity anu, long instanceId, AnimationState<AnuEntity> state) {
        super.setCustomAnimations(anu, instanceId, state);
        if (anu instanceof Parted parted) BossWear.apply(this, parted.parts());
        float partial = state.getPartialTick();
        float tilt = anu.lean() * LEAN_DEGREES * Mth.DEG_TO_RAD; // GeckoLib's +Z lowers the beam's left (+x) end
        boolean turned = !anu.heartLeft();
        getBone("beam").ifPresent(b -> {
            b.setRotZ(b.getRotZ() + tilt);
            if (turned) b.setRotY(b.getRotY() + Mth.PI);
        });
        // A chain undoes the beam's turn so its pan hangs plumb: under a beam turned round, the same tilt undoes it.
        for (String chain : new String[] {"chain_l", "chain_r"}) {
            getBone(chain).ifPresent(b -> {
                b.setRotZ(b.getRotZ() + (turned ? tilt : -tilt));
                if (turned) b.setRotY(b.getRotY() + Mth.PI);
            });
        }
        float health = anu.getMaxHealth() > 0.0F ? anu.getHealth() / anu.getMaxHealth() : 1.0F;
        float rate = 0.12F + 0.5F * (1.0F - health); // beats a second-ish, then racing as he weakens
        float t = anu.tickCount + partial;
        beat = 0.55F + 0.45F * (float) Math.pow(Math.abs(Mth.sin(t * rate)), 6.0);
        lit = anu.deathTime > 0 ? Mth.clamp(1.0F - (anu.deathTime + partial) / DEATH_TICKS, 0.0F, 1.0F) : 1.0F;
    }

    @Override
    public float glow(GeoBone bone) {
        return switch (bone.getName()) {
            case "root" -> lit;
            case "heart_glow" -> lit * beat;
            default -> -1.0F; // every other glow rides on its parent's
        };
    }
}

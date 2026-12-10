package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.prism.PrismChoirEntity;
import com.cybersicilian.exile_frontier.boss.prism.PrismChoirRig;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Prism Choir's GeckoLib model ({@code geo/entity/prism_choir.geo.json}, its animations, its skin, drawn
 * see-through where the crystal is, and {@code prism_choir_glowmask.png}: the clappers, the key and the tint bands).
 * A bell's tint band glows only while that bell sings; the clappers dim while it is unvoiced; a shattered bell hides
 * through {@link BossWear}; once the hoop has broken (phase 3) the hoop and everything on it hides and the heart hangs
 * alone. Over its death clip the key goes out.
 */
public class PrismChoirGeoModel extends DefaultedEntityGeoModel<PrismChoirEntity> implements BossGeoRenderer.GlowStrength {
    private final boolean[] singing = new boolean[PrismChoirRig.BELL_COUNT];
    private boolean unvoiced;
    private float lit = 1.0F;

    public PrismChoirGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "prism_choir"), false);
    }

    @Override
    public void setCustomAnimations(PrismChoirEntity choir, long instanceId, AnimationState<PrismChoirEntity> state) {
        super.setCustomAnimations(choir, instanceId, state);
        BossWear.apply(this, choir.parts());
        getBone(PrismChoirRig.HOOP).ifPresent(b -> b.setHidden(choir.heartFree()));
        for (int n = 0; n < singing.length; n++) singing[n] = choir.singing(n);
        unvoiced = choir.unvoiced();
        float partial = state.getPartialTick();
        lit = choir.deathTime > 0
                ? Mth.clamp(1.0F - (choir.deathTime + partial) / PrismChoirRig.DEATH_TICKS, 0.0F, 1.0F) : 1.0F;
    }

    @Override
    public float glow(GeoBone bone) {
        String name = bone.getName();
        if (name.equals("root")) return lit;
        if (name.startsWith("bell_") && name.endsWith("_band")) return singing[bellOf(name)] ? lit : 0.0F;
        if (name.startsWith("bell_") && name.endsWith("_clapper")) return (unvoiced ? 0.25F : 1.0F) * lit;
        return -1.0F; // every other glow rides on its parent's
    }

    private static int bellOf(String name) {
        int n = name.charAt("bell_".length()) - '0';
        return n >= 0 && n < PrismChoirRig.BELL_COUNT ? n : 0;
    }
}

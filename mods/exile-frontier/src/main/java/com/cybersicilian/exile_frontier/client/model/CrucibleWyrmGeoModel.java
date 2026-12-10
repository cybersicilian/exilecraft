package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.wyrm.CrucibleWyrmEntity;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Crucible Wyrm's GeckoLib model ({@code geo/entity/crucible_wyrm.geo.json}, its clips, its skin and
 * {@code crucible_wyrm_glowmask.png}: the beads' white-hot cores, the throat, the eyes and the crest; #3104). Its glow
 * dwindles bead by bead as their shells shatter (the plan's read of the fight's progress), eased so a break never
 * pops, and over its 100-tick death it goes out. Shattered shells show through {@link BossWear}: the dark core left in
 * the chain.
 */
public class CrucibleWyrmGeoModel extends DefaultedEntityGeoModel<CrucibleWyrmEntity>
        implements BossGeoRenderer.GlowStrength {
    private static final float DEATH_TICKS = 100.0F;
    /** Its glow with every bead spent, and what all eighteen add. */
    private static final float SPENT = 0.35F, WHOLE = 0.65F;
    private static final float EASE = 0.15F;

    private float lit = 1.0F;

    public CrucibleWyrmGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "crucible_wyrm"), false);
    }

    @Override
    public void setCustomAnimations(CrucibleWyrmEntity wyrm, long instanceId, AnimationState<CrucibleWyrmEntity> state) {
        super.setCustomAnimations(wyrm, instanceId, state);
        BossWear.apply(this, wyrm.parts());
        float want = SPENT + WHOLE * wyrm.beadsLeft();
        if (wyrm.deathTime > 0) {
            want *= Mth.clamp(1.0F - (wyrm.deathTime + state.getPartialTick()) / DEATH_TICKS, 0.0F, 1.0F);
        }
        lit += (want - lit) * EASE;
    }

    @Override
    public float glow(GeoBone bone) {
        return bone.getName().equals("root") ? lit : -1.0F; // every glow below rides on the root's
    }
}

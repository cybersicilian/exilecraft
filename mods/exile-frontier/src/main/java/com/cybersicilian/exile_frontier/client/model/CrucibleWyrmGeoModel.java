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
    private static final int BEADS = 18;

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
        trail(wyrm);
    }

    /**
     * Bends the chain along the path the head swam (#3145), on top of what its clips pose. Each {@code bead_NN} is a
     * child of the one before, so each turns by how much the path's heading changes over its own length; a bone's y
     * turn runs against an entity's yaw, hence the minus. Dying, the chain is its death clip's alone.
     */
    private void trail(CrucibleWyrmEntity wyrm) {
        if (wyrm.deathTime > 0 || wyrm.spine().empty()) return;
        float before = wyrm.yBodyRot;
        for (int i = 1; i <= BEADS; i++) {
            float yaw = wyrm.spine().yaw(1.25 + 2.0 * (i - 1));
            float turn = Mth.wrapDegrees(yaw - before) * Mth.DEG_TO_RAD;
            before = yaw;
            getBone(String.format("bead_%02d", i)).ifPresent(b -> b.setRotY(b.getRotY() - turn));
        }
    }

    @Override
    public float glow(GeoBone bone) {
        return bone.getName().equals("root") ? lit : -1.0F; // every glow below rides on the root's
    }
}

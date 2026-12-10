package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.dreadqueen.DreadQueenEntity;
import com.cybersicilian.exile_frontier.boss.parts.Parted;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Dread Queen's GeckoLib model ({@code geo/entity/dread_queen.geo.json}, its animations, skin and glowmask: her
 * eyes, the crown's points and the skull on her staff). Her head follows her gaze. Broken parts show through
 * {@link BossWear}: the crown cracked off, the throne broken up, the sword arm at its stump. Her glow goes out over
 * the 110-tick death.
 */
public class DreadQueenGeoModel extends DefaultedEntityGeoModel<DreadQueenEntity> implements BossGeoRenderer.GlowStrength {
    private static final float DEATH_TICKS = 110.0F;

    private float lit = 1.0F;

    public DreadQueenGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "dread_queen"), true);
    }

    @Override
    public void setCustomAnimations(DreadQueenEntity queen, long instanceId, AnimationState<DreadQueenEntity> state) {
        super.setCustomAnimations(queen, instanceId, state);
        if (queen instanceof Parted parted) BossWear.apply(this, parted.parts());
        lit = queen.deathTime > 0
                ? Mth.clamp(1.0F - (queen.deathTime + state.getPartialTick()) / DEATH_TICKS, 0.0F, 1.0F) : 1.0F;
    }

    @Override
    public float glow(GeoBone bone) {
        return bone.getName().equals("root") ? lit : -1.0F;
    }
}

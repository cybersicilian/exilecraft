package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.dreadlich.DreadLichEntity;
import com.cybersicilian.exile_frontier.boss.parts.Parted;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Dread Lich's GeckoLib model ({@code geo/entity/dread_lich.geo.json}, its animations, skin and glowmask: the face
 * flame, the ribs' fire and the lantern). His head follows his gaze. Broken parts show through {@link BossWear}: the
 * ribs cracked off, the right arm at its stump, the staff snapped. His fires burn lower as his health goes (the plan's
 * "the flame gutters low") and go out over the 100-tick death.
 */
public class DreadLichGeoModel extends DefaultedEntityGeoModel<DreadLichEntity> implements BossGeoRenderer.GlowStrength {
    private static final float DEATH_TICKS = 100.0F;
    /** How low the fires burn at his last sliver of health. */
    private static final float LOWEST = 0.45F;

    private float lit = 1.0F;

    public DreadLichGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "dread_lich"), true);
    }

    @Override
    public void setCustomAnimations(DreadLichEntity lich, long instanceId, AnimationState<DreadLichEntity> state) {
        super.setCustomAnimations(lich, instanceId, state);
        if (lich instanceof Parted parted) BossWear.apply(this, parted.parts());
        float health = Mth.clamp(lich.getHealth() / lich.getMaxHealth(), 0.0F, 1.0F);
        float burning = LOWEST + (1.0F - LOWEST) * health;
        lit = lich.deathTime > 0
                ? burning * Mth.clamp(1.0F - (lich.deathTime + state.getPartialTick()) / DEATH_TICKS, 0.0F, 1.0F)
                : burning;
    }

    @Override
    public float glow(GeoBone bone) {
        return bone.getName().equals("root") ? lit : -1.0F;
    }
}

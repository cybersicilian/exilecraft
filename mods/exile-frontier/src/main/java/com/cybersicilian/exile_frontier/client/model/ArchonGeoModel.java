package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.archon.ArchonEntity;
import com.cybersicilian.exile_frontier.boss.archon.ArchonRig;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Archon's GeckoLib model ({@code geo/entity/archon.geo.json}, its animations, skin and glowmask: the visor, the
 * panel's digit, the Count's lamps and the fork's tines). The Count's lamps light from the synced count: lamp
 * {@code n} burns while {@code n < count}, so they go out up the left post, along the top and down the right, as the
 * plan reads. The shell, its wings and the lamp frame hide once Iteration One has taken it off; broken wings hide
 * through {@link BossWear}. The head turns to its look.
 */
public class ArchonGeoModel extends DefaultedEntityGeoModel<ArchonEntity> implements BossGeoRenderer.GlowStrength {
    private int count = ArchonRig.LAMPS;
    private float lit = 1.0F;

    public ArchonGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "archon"), true);
    }

    @Override
    public void setCustomAnimations(ArchonEntity archon, long instanceId, AnimationState<ArchonEntity> state) {
        super.setCustomAnimations(archon, instanceId, state);
        BossWear.apply(this, archon.parts());
        getBone(ArchonRig.SHELL).ifPresent(b -> b.setHidden(!archon.shelled()));
        count = archon.count();
        lit = archon.deathTime > 0
                ? Mth.clamp(1.0F - (archon.deathTime + state.getPartialTick()) / ArchonRig.DEATH_TICKS, 0.0F, 1.0F) : 1.0F;
    }

    @Override
    public float glow(GeoBone bone) {
        String name = bone.getName();
        if (name.startsWith("lamp_") && !name.startsWith("lamp_mount")) {
            int n = Integer.parseInt(name.substring("lamp_".length()));
            return n < count ? lit : 0.0F;
        }
        if (name.equals("root")) return lit;
        return -1.0F;
    }
}

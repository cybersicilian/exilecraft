package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.echoes.EchoEntity;
import com.cybersicilian.exile_frontier.boss.echoes.EchoesRig.Echo;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * An Echo's GeckoLib model, one per {@link Echo} ({@code geo/entity/<model>.geo.json}, its animations, skin and
 * glowmask: every core glows Resonance white-blue, the Fall's tail Starglass gold, the Chord's seams teal). Cracked-off
 * shell plates hide through {@link BossWear}. Over Set in the Sky the shell's light goes out while the core keeps
 * burning as it rises.
 */
public class EchoGeoModel extends DefaultedEntityGeoModel<EchoEntity> implements BossGeoRenderer.GlowStrength {
    private final Echo echo;
    private float lit = 1.0F;

    public EchoGeoModel(Echo echo) {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, echo.model), false);
        this.echo = echo;
    }

    @Override
    public void setCustomAnimations(EchoEntity entity, long instanceId, AnimationState<EchoEntity> state) {
        super.setCustomAnimations(entity, instanceId, state);
        BossWear.apply(this, entity.parts());
        lit = entity.deathTime > 0 ? Mth.clamp(1.0F - (entity.deathTime + state.getPartialTick()) / 60.0F, 0.0F, 1.0F) : 1.0F;
    }

    @Override
    public float glow(GeoBone bone) {
        String name = bone.getName();
        if (name.equals(echo.core)) return 1.0F; // the star itself never goes out: it rises and stays
        if (name.equals("root")) return lit;
        return -1.0F;
    }
}

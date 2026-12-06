package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.Parted;
import com.cybersicilian.exile_frontier.boss.selenarch.SelenarchEntity;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Selenarch's GeckoLib model ({@code geo/entity/selenarch.geo.json}, its {@code selenarch.animation.json} and its
 * skin and {@code selenarch_glowmask.png}: the horn rings and the eyes). Its head follows its gaze. Broken parts show
 * through {@link BossWear}: a fleece plate gone to its stump, the hide under it bared, the left horn snapped. Over its
 * 100-tick death clip its horn rings go out.
 */
public class SelenarchGeoModel extends DefaultedEntityGeoModel<SelenarchEntity> implements BossGeoRenderer.GlowStrength {
    /** Its death clip's length in ticks: the rings are dark by its end. */
    private static final float DEATH_TICKS = 100.0F;

    private float lit = 1.0F;

    public SelenarchGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "selenarch"), true);
    }

    @Override
    public void setCustomAnimations(SelenarchEntity ram, long instanceId, AnimationState<SelenarchEntity> state) {
        super.setCustomAnimations(ram, instanceId, state);
        if (ram instanceof Parted parted) BossWear.apply(this, parted.parts());
        float partial = state.getPartialTick();
        lit = ram.deathTime > 0 ? Mth.clamp(1.0F - (ram.deathTime + partial) / DEATH_TICKS, 0.0F, 1.0F) : 1.0F;
    }

    @Override
    public float glow(GeoBone bone) {
        return bone.getName().equals("root") ? lit : -1.0F; // every glow below rides on the root's
    }
}

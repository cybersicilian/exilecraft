package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.consort.GleamConsortEntity;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Gleam Consort's GeckoLib model ({@code geo/entity/gleam_consort.geo.json}, its clips, its skin and
 * {@code gleam_consort_glowmask.png}: the core, the cross crack, the crown and the eyes' glints; #3025). The core's light
 * is the server's ({@link GleamConsortEntity#coreLight}: dim through a blink, out at death), eased so it never pops.
 * Broken plates and doors show through {@link BossWear}: gone to their hinges, the gel bared under them.
 */
public class GleamConsortGeoModel extends DefaultedEntityGeoModel<GleamConsortEntity>
        implements BossGeoRenderer.GlowStrength {
    /** Its death clip's length in ticks: the core is dark by its end. */
    private static final float DEATH_TICKS = 60.0F;
    /** How far the drawn light closes on the server's a frame. */
    private static final float EASE = 0.25F;

    private float lit = 1.0F;

    public GleamConsortGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "gleam_consort"), false);
    }

    @Override
    public void setCustomAnimations(GleamConsortEntity consort, long instanceId, AnimationState<GleamConsortEntity> state) {
        super.setCustomAnimations(consort, instanceId, state);
        BossWear.apply(this, consort.parts());
        float want = consort.coreLight();
        if (consort.deathTime > 0) {
            want *= Mth.clamp(1.0F - (consort.deathTime + state.getPartialTick()) / DEATH_TICKS, 0.0F, 1.0F);
        }
        lit += (want - lit) * EASE;
    }

    @Override
    public float glow(GeoBone bone) {
        return bone.getName().equals("root") ? lit : -1.0F; // every glow below rides on the root's
    }
}

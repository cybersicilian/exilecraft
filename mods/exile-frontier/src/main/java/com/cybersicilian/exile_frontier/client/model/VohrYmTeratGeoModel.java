package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.vohr.VohrYmTeratEntity;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * Vohr Ym Terat's GeckoLib model ({@code geo/entity/vohr_ym_terat.geo.json}, built by
 * {@code tools/textures/boss_drafts/vohr_ym_terat_rig.py} and {@code bosses.py}). Her white burns full bright; while
 * she hangs Unpaid it gutters like a candle in a draught, and over her death clip it goes out. Broken parts show
 * through {@link BossWear}: the mask cracked through and gone, the spire snapped to its stump (the mask then hangs
 * crooked off its empty clasp), the blade sheared off the haft. Through Pierce the spike leaves her shadow for her
 * left hand (0.6 s), flies (1.3 s to 2.6 s, the server's particles), and is driven home (3.0 s). In the Dissonant
 * encore (phase 3) the mask is gone, torn off its spike.
 */
public class VohrYmTeratGeoModel extends DefaultedEntityGeoModel<VohrYmTeratEntity> implements BossGeoRenderer.GlowStrength {
    private static final String[] ZONES = {"mask", "spike", "blade"};
    /** Pierce, in ticks from its cue: the spike drawn out, thrown, back in her hand, driven home. */
    private static final float DRAWN = 12, THROWN = 26, CAUGHT = 52, HOME = 60;
    private static final float DEATH_TICKS = 60.0F;
    /** The mask's slump off a broken spike, in radians. */
    private static final float CROOKED = 0.42F;

    private float alive = 1.0F;
    private float gutter = 1.0F;

    public VohrYmTeratGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "vohr_ym_terat"), false);
    }

    @Override
    public void setCustomAnimations(VohrYmTeratEntity her, long instanceId, AnimationState<VohrYmTeratEntity> state) {
        super.setCustomAnimations(her, instanceId, state);
        float partial = state.getPartialTick();
        BossWear.apply(this, her.parts(), ZONES);
        boolean spikeGone = her.parts().wear("spike") >= 3;
        float t = her.sincePierce(partial);
        boolean inHand = (t >= DRAWN && t < THROWN) || (t >= CAUGHT && t < HOME);
        boolean out = t >= DRAWN && t < HOME;
        getBone("held_spike").ifPresent(b -> b.setHidden(!inHand || spikeGone));
        if (out && !spikeGone) getBone("spike").ifPresent(b -> b.setHidden(true));
        if (her.phase() >= 3) getBone("mask").ifPresent(b -> b.setHidden(true)); // the encore: torn off its spike
        else if (spikeGone) getBone("mask").ifPresent(b -> {
            b.setRotZ(b.getRotZ() - CROOKED);
            b.setPosY(b.getPosY() - 1.5F);
        });
        alive = her.deathTime > 0 ? Mth.clamp(1.0F - (her.deathTime + partial) / DEATH_TICKS, 0.0F, 1.0F) : 1.0F;
        if (her.unpaidNow(partial)) {
            float k = her.tickCount + partial;
            gutter = 0.35F + 0.3F * Mth.abs(Mth.sin(k * 0.9F) * Mth.cos(k * 0.37F));
        } else {
            gutter = 1.0F;
        }
    }

    @Override
    public float glow(GeoBone bone) {
        return bone.getName().equals("root") ? alive * gutter : -1.0F; // every glow below rides on the root's
    }
}

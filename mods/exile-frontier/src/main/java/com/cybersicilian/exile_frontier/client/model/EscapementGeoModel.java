package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.escapement.EscapementEntity;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Escapement's GeckoLib model ({@code geo/entity/escapement.geo.json}, its clips, its skin and
 * {@code escapement_glowmask.png}: the pendulum bob, the dial's numerals and the twelve tooth tips; #3103). A tooth
 * thrown off the wheel is hidden (the synced {@code TEETH} mask), as the Tolling Ring hides its shown parts, and the
 * wheel steps a tooth a second on the boss's own clock (stopped in a lock), on top of whatever clip plays. The bob
 * glows brighter as banked hits fill its mainspring, and over its 100-tick death the glow goes out. Broken parts show
 * through {@link BossWear}.
 */
public class EscapementGeoModel extends DefaultedEntityGeoModel<EscapementEntity> implements BossGeoRenderer.GlowStrength {
    private static final float DEATH_TICKS = 100.0F;
    /** The glow at rest, and how much a full mainspring adds. */
    private static final float BASE = 0.75F, BANK = 0.25F;

    /** The wheel's beat (ticks), the click into the next tooth (ticks) and a tooth's turn (degrees). */
    private static final float BEAT = 20.0F, CLICK = 2.4F, TOOTH = 30.0F;

    private float lit = BASE;

    /** Eased past its mark and back, as a wheel snaps against the pallet. */
    private static float outBack(float x) {
        float c = 1.70158F, y = x - 1.0F;
        return 1.0F + (c + 1.0F) * y * y * y + c * y * y;
    }

    public EscapementGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "escapement"), false);
    }

    @Override
    public void setCustomAnimations(EscapementEntity clock, long instanceId, AnimationState<EscapementEntity> state) {
        super.setCustomAnimations(clock, instanceId, state);
        BossWear.apply(this, clock.parts());
        // The wheel steps a tooth (30 degrees) a second on its own clock, so no looped clip has to wind it back: a clip
        // that turned it a whole number of teeth and restarted would jump a gap where a tooth was thrown.
        float beat = (clock.running() + (clock.frozen() ? 0.0F : state.getPartialTick())) / BEAT;
        float into = Mth.clamp((beat - Mth.floor(beat)) * BEAT / CLICK, 0.0F, 1.0F);
        float turn = (float) Math.toRadians(-TOOTH * ((Mth.floor(beat) % 12) + outBack(into)));
        getBone("escape_wheel").ifPresent(b -> b.setRotZ(b.getRotZ() + turn));
        for (int i = 0; i < 12; i++) {
            int tooth = i;
            getBone("tooth_" + i).ifPresent(b -> b.setHidden(!clock.hasTooth(tooth)));
        }
        float want = BASE + BANK * clock.banked();
        if (clock.deathTime > 0) {
            want *= Mth.clamp(1.0F - (clock.deathTime + state.getPartialTick()) / DEATH_TICKS, 0.0F, 1.0F);
        }
        lit += (want - lit) * 0.25F;
    }

    @Override
    public float glow(GeoBone bone) {
        return bone.getName().equals("root") ? lit : -1.0F; // every glow below rides on the root's
    }
}

package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.SlagRegentEntity;
import com.cybersicilian.exile_frontier.client.BossGeoRenderer;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Slag Regent's GeckoLib model ({@code geo/entity/slag_regent.geo.json}, built by {@code tools/textures/bosses.py}).
 * Its head follows its gaze. Each crown flue shows its molten mouth while it draws and its damper while it is choked,
 * eased as the entity eases the flaps ({@link SlagRegentEntity#flap}), so a choke reads on the crown the moment the
 * court's dampers shut. The magma seam under each plate glows as the plate breathes: bright as it swells on the
 * inhale, cooling as it settles, and never cooling as far as the shed nears ({@link SlagRegentEntity#strain}). Broken
 * parts show through {@link BossWear}, a broken plate taking its seam with it.
 */
public class SlagRegentGeoModel extends DefaultedEntityGeoModel<SlagRegentEntity>
        implements BossGeoRenderer.GlowStrength {
    /** Flap index (outer 0-3, centre 4) to flue bone. */
    private static final String[] FLUES = {"flue_1", "flue_2", "flue_3", "flue_4", "flue_centre"};
    private static final String[] ZONES = {"plate_chest", "plate_back", "plate_left", "plate_right", "maul", "ladle"};
    /** The magma seam under each plate, which the breathe clip swells. */
    private static final Set<String> SEAMS = Set.of("plate_chest_heat", "plate_back_heat", "plate_left_heat",
            "plate_right_heat");
    /** A seam's scale at rest and at the full inhale in the breathe clip (boss_drafts/slag_regent.choreo.json). */
    private static final float SEAM_REST = 0.94F;
    private static final float SEAM_FULL = 1.06F;

    /** The Regent being drawn: its {@link SlagRegentEntity#strain}. */
    private float strain;

    public SlagRegentGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "slag_regent"), true);
    }

    @Override
    public void setCustomAnimations(SlagRegentEntity regent, long instanceId, AnimationState<SlagRegentEntity> state) {
        super.setCustomAnimations(regent, instanceId, state);
        float partial = state.getPartialTick();
        for (int i = 0; i < FLUES.length; i++) {
            float open = regent.flap(i, partial);
            getBone(FLUES[i] + "_lit").ifPresent(b -> b.setHidden(open < 0.35F));
            getBone(FLUES[i] + "_shut").ifPresent(b -> {
                b.setHidden(open > 0.95F);
                b.setRotX(b.getInitialSnapshot().getRotX() - open * 1.6F);   // the damper swings up off the mouth as it opens
            });
        }
        BossWear.apply(this, regent.parts(), ZONES);
        strain = regent.strain();
        // Dying, the slag in it sets: every glow goes dark by the time it hangs slumped (SlagRegentEntity.deathBeat).
        lit = regent.isDeadOrDying() ? 1.0F - Mth.clamp((regent.deathTime + partial) / SET_TICKS, 0.0F, 1.0F) : 1.0F;
    }

    /** Ticks into its death its glow takes to go out. */
    private static final float SET_TICKS = 50.0F;
    /** How much of its glow is left: 1 alive, falling to 0 as it dies. */
    private float lit = 1.0F;

    @Override
    public float glow(GeoBone bone) {
        // the roots carry the dying glow down to every bone (a bone's glow scales what it inherits)
        if (!SEAMS.contains(bone.getName())) return bone.getParent() == null && lit < 1.0F ? lit : -1.0F;
        float swell = Mth.clamp((bone.getScaleX() - SEAM_REST) / (SEAM_FULL - SEAM_REST), 0.0F, 1.0F);
        float cool = 0.25F + 0.5F * strain; // how far a seam cools between breaths
        return cool + (1.0F - cool) * swell;
    }
}

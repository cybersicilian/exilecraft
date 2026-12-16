package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.kaplan.KaplanEntity;
import com.cybersicilian.exile_frontier.boss.kaplan.KaplanLegs;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * Kaplan's GeckoLib model ({@code geo/entity/kaplan.geo.json}, built by {@code tools/textures/boss_drafts/kaplan_rig.py}
 * and {@code bosses.py}), drawn at scale 2 ({@code FrontierClient}): rig pixels are 8 to a block on screen.
 *
 * <p>The clamp on his back sheds by phase (docs/bosses/23-kaplan.md, Model): in phase 3 its cap and middle are gone and
 * the fire inside shows through, in phase 4 the rest of the earth. His face stays under the mask until the mask
 * breaks; broken hoops, mask and beard hide by {@link BossWear} ({@code KaplanParts}).
 *
 * <p>On his feet his clips key no legs: each foot stands where the server's stride has it ({@link KaplanEntity#feet()},
 * along the Span whichever way he faces). A leg is solved in two bones to its foot, splayed out to it sideways, and a
 * foot moving between bays is lifted. A straddle wider than his legs reach lowers his hips until they do. The legs reach
 * from wherever the clip has put his hips (a gathering dip, the lunge after a blow), so his feet stay on the deck. A
 * lifted foot's toes hang, on top of what the clip does with them (idle and walk key every toe each frame).
 */
public class KaplanGeoModel extends DefaultedEntityGeoModel<KaplanEntity> {
    /** Toes a foot, and how far they hang from a foot lifted all the way (radians, at the ball and at the claw). */
    private static final int TOES = 3;
    private static final float TOE_HANG = 0.5F, TALON_HANG = 0.35F;

    public KaplanGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "kaplan"), false);
    }

    @Override
    public void setCustomAnimations(KaplanEntity him, long instanceId, AnimationState<KaplanEntity> state) {
        super.setCustomAnimations(him, instanceId, state);
        BossWear.apply(this, him.parts()); // first: the phase's sheds below have the last word
        int phase = him.phase();
        hide("clamp_cap", phase >= 3);
        hide("clamp_mid", phase >= 3);
        hide("clamp_base", phase >= 4);
        hide("fire", phase < 3);
        hide("face", !him.parts().broken("mask"));
        if (him.mode() == KaplanEntity.Mode.STAND && him.deathTime == 0) stride(him, state.getPartialTick());
    }

    private void hide(String name, boolean hidden) {
        getBone(name).ifPresent(b -> b.setHidden(hidden));
    }

    /**
     * Stands each foot where the stride has it, by the same solve the server stands his leg hitboxes on
     * ({@link KaplanLegs#stand}, #3136), reaching from wherever the clip has put his hips (file axes: y up, -z ahead).
     * GeckoLib's rotations: x and y turned back from the file's, z kept.
     */
    private void stride(KaplanEntity him, float partial) {
        float hipsUp = getBone("hips").map(b -> b.getPosY()).orElse(0.0F);
        float hipsAhead = -getBone("hips").map(b -> b.getPosZ()).orElse(0.0F);
        KaplanLegs.Solve solve = KaplanLegs.stand(him, him.drawnFeet, partial, hipsUp, hipsAhead);
        getBone("root").ifPresent(b -> b.setPosY(-solve.lower()));
        for (int i = 0; i < 2; i++) {
            String name = i == 0 ? "left" : "right";
            KaplanLegs.Leg leg = solve.leg(i);
            set(name + "_thigh", leg.thigh(), -leg.roll());
            set(name + "_shin", leg.shin() - leg.thigh(), 0.0F);
            set(name + "_foot", -leg.shin(), leg.roll());
            for (int toe = 0; toe < TOES; toe++) {
                hang(name + "_toe_" + toe, TOE_HANG * leg.lift());
                hang(name + "_talon_" + toe, TALON_HANG * leg.lift());
            }
        }
    }

    /** Bends a toe's joint {@code by} radians down from where the clip has it (GeckoLib's x is the file's, turned back). */
    private void hang(String name, float by) {
        if (by > 0.0F) getBone(name).ifPresent(b -> b.setRotX(b.getRotX() - by));
    }

    private void set(String name, float pitch, float roll) {
        getBone(name).ifPresent(b -> {
            b.setRotX(pitch);
            b.setRotZ(roll);
        });
    }
}

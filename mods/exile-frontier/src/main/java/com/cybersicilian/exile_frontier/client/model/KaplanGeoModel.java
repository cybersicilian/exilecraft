package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.kaplan.KaplanEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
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
 * from wherever the clip has put his hips (a gathering dip, the lunge after a blow), so his feet stay on the deck.
 */
public class KaplanGeoModel extends DefaultedEntityGeoModel<KaplanEntity> {
    /** Rig pixels a block on screen. */
    private static final float PX = 8.0F;
    /** The rig's hip height, ankle height over the sole, thigh and shin lengths, and each hip's x (rig pixels). */
    private static final float HIP = 136.0F, ANKLE = 12.0F, THIGH = 64.0F, SHIN = 60.0F, HIP_X = 38.0F;
    /** The most a leg is stretched, as a share of its length: never locked straight. */
    private static final float STRETCH = 0.97F;
    /** How high a foot between bays is lifted at most (rig pixels), and the speed (blocks a tick) that lifts it all. */
    private static final float LIFT = 28.0F, STEP_SPEED = 0.6F;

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

    /** Stands each foot where the stride has it (GeckoLib's rotations: x and y turned back from the file's, z kept). */
    private void stride(KaplanEntity him, float partial) {
        float[] s = him.drawnFeet; // last tick's z of each foot, this tick's, each foot's lift, the tick they were read
        Vector3f feet = him.feet();
        if (s[6] != him.tickCount) {
            s[0] = s[2];
            s[1] = s[3];
            s[2] = feet.x;
            s[3] = feet.y;
            for (int f = 0; f < 2; f++) {
                float lift = Mth.clamp(Math.abs(s[2 + f] - s[f]) / STEP_SPEED, 0.0F, 1.0F);
                s[4 + f] = Mth.lerp(0.5F, s[4 + f], lift);
            }
            s[6] = him.tickCount;
        }
        float yaw = Mth.rotLerp(partial, him.yBodyRotO, him.yBodyRot) * Mth.DEG_TO_RAD;
        float sin = Mth.sin(yaw), cos = Mth.cos(yaw);
        float[] ahead = new float[2], left = new float[2];
        for (int f = 0; f < 2; f++) {
            float dx = f == 0 ? -KaplanEntity.FOOT_X : KaplanEntity.FOOT_X;
            float dz = Mth.lerp(partial, s[f], s[2 + f]);
            left[f] = (dx * cos + dz * sin) * PX;
            ahead[f] = (-dx * sin + dz * cos) * PX;
        }
        // The clip's own move of his hips (file axes: y up, -z ahead), which the legs reach from.
        float hipsUp = getBone("hips").map(b -> b.getPosY()).orElse(0.0F);
        float hipsAhead = -getBone("hips").map(b -> b.getPosZ()).orElse(0.0F);
        for (int f = 0; f < 2; f++) ahead[f] -= hipsAhead;
        float hip = HIP + hipsUp;
        int leftFoot = left[0] >= left[1] ? 0 : 1;
        float drop = 0.0F;
        float[] lift = {s[4 + leftFoot] * LIFT, s[5 - leftFoot] * LIFT};
        for (int leg = 0; leg < 2; leg++) {
            int f = leg == 0 ? leftFoot : 1 - leftFoot;
            float side = left[f] - (leg == 0 ? HIP_X : -HIP_X);
            float most = (THIGH + SHIN) * STRETCH;
            float reachable = most * most - ahead[f] * ahead[f] - side * side;
            float high = reachable > 0 ? Mth.sqrt(reachable) : 0.0F;
            drop = Math.max(drop, hip - ANKLE - lift[leg] - high);
        }
        float hipY = hip - Math.max(0.0F, drop);
        float lower = Math.max(0.0F, drop);
        getBone("root").ifPresent(b -> b.setPosY(-lower));
        for (int leg = 0; leg < 2; leg++) {
            int f = leg == 0 ? leftFoot : 1 - leftFoot;
            String name = leg == 0 ? "left" : "right";
            float side = left[f] - (leg == 0 ? HIP_X : -HIP_X);
            float down = hipY - ANKLE - lift[leg];
            float roll = (float) Math.atan2(side, down);
            reach(name, ahead[f], -Mth.sqrt(down * down + side * side), roll);
        }
    }

    /**
     * One leg to a foot {@code ahead} pixels ahead of its hip and {@code rise} above it (negative, below), splayed by
     * {@code roll} radians toward the foot: the knee bends forward, the foot is set level.
     */
    private void reach(String leg, float ahead, float rise, float roll) {
        float d = Mth.clamp(Mth.sqrt(ahead * ahead + rise * rise), Math.abs(THIGH - SHIN) + 1.0E-3F, THIGH + SHIN - 1.0E-3F);
        float base = (float) Math.atan2(rise, ahead);
        float inner = (float) Math.acos(Mth.clamp((THIGH * THIGH + d * d - SHIN * SHIN) / (2 * THIGH * d), -1.0F, 1.0F));
        float a1 = base + inner;
        float kx = THIGH * Mth.cos(a1), ky = THIGH * Mth.sin(a1);
        float a2 = (float) Math.atan2(rise - ky, ahead - kx);
        // The file's pitch of a bone hanging at angle a above level is -(a + 90 degrees); GeckoLib's is its negative.
        float thigh = a1 + Mth.HALF_PI, shin = a2 + Mth.HALF_PI;
        set(leg + "_thigh", thigh, -roll);
        set(leg + "_shin", shin - thigh, 0.0F);
        set(leg + "_foot", -shin, roll);
    }

    private void set(String name, float pitch, float roll) {
        getBone(name).ifPresent(b -> {
            b.setRotX(pitch);
            b.setRotZ(roll);
        });
    }
}

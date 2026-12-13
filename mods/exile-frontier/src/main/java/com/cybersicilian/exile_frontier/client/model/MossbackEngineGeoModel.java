package com.cybersicilian.exile_frontier.client.model;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.mossback.MossbackEngineEntity;
import com.cybersicilian.exile_frontier.boss.parts.Parted;
import com.cybersicilian.exile_frontier.boss.parts.Sag;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Mossback Engine's GeckoLib model ({@code geo/entity/mossback_engine.geo.json}, docs/bosses/05-mossback-engine.md
 * § Model, "What the fight code sets"): its moss shows until the Burn-off, then the heat seams at its joints and its
 * whistles' mouths glow instead; without the moss a curled or flipped pose stands lower, so the root drops 3 px.
 * Broken legs show their stumps through {@link BossWear}, and the legs it has left stay on the floor as its body sinks
 * and lists over them ({@link #plant}, #2737).
 */
public class MossbackEngineGeoModel extends DefaultedEntityGeoModel<MossbackEngineEntity> {
    private static final List<String> MOSS = List.of("moss_head", "moss1", "moss2", "moss3", "moss4", "moss5", "moss_tail");
    private static final List<String> HOT = List.of("seam_1", "seam_2", "seam_3", "seam_4", "seam_5", "seam_6",
            "stack_l_mouth", "stack_r_mouth");
    /** Model pixels the root drops in a curled pose once the moss is gone. */
    private static final float BARE_DROP = 3.0F;
    private static final List<String> LEGS = List.of("leg_l2", "leg_r2", "leg_l3", "leg_r3", "leg_l4", "leg_r4");
    /** The most a leg is swung at its hip to keep its foot on the floor, radians. */
    private static final float MOST_SWING = 1.2F;

    public MossbackEngineGeoModel() {
        super(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "mossback_engine"), true);
    }

    @Override
    public void setCustomAnimations(MossbackEngineEntity engine, long instanceId, AnimationState<MossbackEngineEntity> state) {
        super.setCustomAnimations(engine, instanceId, state);
        if (engine instanceof Parted parted) BossWear.apply(this, parted.parts());
        boolean burned = engine.burned();
        for (String bone : MOSS) getBone(bone).ifPresent(b -> b.setHidden(burned));
        for (String bone : HOT) getBone(bone).ifPresent(b -> b.setHidden(!burned));
        boolean curled = switch (engine.stance()) {
            case FLIPPED, GYRE, DIGGING, LOCKED, TUNNELLING -> true;
            default -> false;
        };
        getBone("root").ifPresent(b -> b.setPosY(b.getPosY() - (burned && curled ? BARE_DROP : 0.0F)));
        if (engine.stance() == MossbackEngineEntity.Stance.WALK && engine instanceof Parted parted) {
            plant(parted, state.getPartialTick());
        }
    }

    /**
     * Its feet under a sag (#2737). Its legs are the clips', not planted by IK, so a body that sinks and lists on its
     * lost legs ({@link Sag}) would push the feet it has left through the floor. Each whole leg is swung at its hip,
     * about the body's length, by the angle that puts its foot back on the floor: the hip and the foot's rest spot
     * from the model, the body's turn as the renderer draws it (lowered, rolled about z, pitched about x; GeckoLib's
     * space, pixels). With no sag the angle is nothing, and the clips' own leg motion is kept on top of it.
     */
    private void plant(Parted parted, float partial) {
        Sag.Pose hang = Sag.pose(parted, partial);
        if (hang.none()) return;
        Matrix4f turn = new Matrix4f().translate(0.0F, -hang.drop(), 0.0F).rotateZ(hang.roll() * Mth.DEG_TO_RAD)
                .rotateX(-hang.pitch() * Mth.DEG_TO_RAD);
        float rx = turn.m01(), ry = turn.m11(), rz = turn.m21(), down = turn.m31(); // world y of a body point
        for (String leg : LEGS) {
            if (parted.parts().broken(leg)) continue;
            GeoBone hip = getBone(leg).orElse(null);
            GeoBone foot = getBone(leg + "_foot").orElse(null);
            if (hip == null || foot == null) continue;
            float hx = hip.getPivotX(), hy = hip.getPivotY(), hz = hip.getPivotZ();
            float vx = foot.getPivotX() - hx, vy = -hy, vz = foot.getPivotZ() - hz; // hip to the foot's sole, at rest
            // The sole's height with the leg swung d about z at the hip: a cos d + b sin d + c; it stands where that is 0.
            float a = rx * vx + ry * vy, b = ry * vx - rx * vy, c = rx * hx + ry * hy + rz * (hz + vz) + down;
            float reach = Mth.sqrt(a * a + b * b);
            if (reach < 1.0E-3F) continue;
            float mid = (float) Mth.atan2(b, a), open = (float) Math.acos(Mth.clamp(-c / reach, -1.0F, 1.0F));
            float one = Mth.wrapDegrees((mid + open) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
            float other = Mth.wrapDegrees((mid - open) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
            float swing = Math.abs(one) <= Math.abs(other) ? one : other;
            hip.setRotZ(hip.getRotZ() + Mth.clamp(swing, -MOST_SWING, MOST_SWING));
        }
    }
}

package com.cybersicilian.exile_frontier.boss.kaplan;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Kaplan's legs on his feet (docs/bosses/23-kaplan.md, How he stands; #2836): each foot stands where the server's
 * stride has it ({@link KaplanEntity#feet()}), a leg is solved in two bones to its foot, splayed out to it sideways,
 * a foot moving between bays is lifted, and a straddle wider than his legs reach lowers his hips until they do. The
 * server stands his leg hitboxes on this solve ({@link #solver}), so a blow at a drawn shin lands on his legs. The
 * client draws the same solve: {@code KaplanGeoModel.stride} calls {@link #stand} (#3136), so the two can't drift.
 *
 * <p>Rig pixels, in his own frame: x to his left, y up from his soles, z ahead; {@link #PX} of them to a block.
 */
public final class KaplanLegs {
    /** Rig pixels a block in the world (the rig drawn at scale 2). */
    public static final float PX = 8.0F;
    /** The rig's hip height, ankle height over the sole, thigh and shin lengths, and each hip's x (rig pixels). */
    static final float HIP = 136.0F, ANKLE = 12.0F, THIGH = 64.0F, SHIN = 60.0F, HIP_X = 38.0F;
    /** The most a leg is stretched, as a share of its length: never locked straight. */
    static final float STRETCH = 0.97F;
    /** How high a foot between bays is lifted at most (rig pixels), and the speed (blocks a tick) that lifts it all. */
    static final float LIFT = 28.0F, STEP_SPEED = 0.6F;
    /** The tracked feet's slots: last tick's z of each foot, this tick's, each foot's lift, the tick they were read. */
    public static final int TRACK = 7;

    private KaplanLegs() {
    }

    /**
     * One leg (0 the model's left, 1 its right): its bones' pitches and its splay as GeckoLib takes them (thigh pitch
     * {@code thigh} and roll {@code -roll}, shin pitch {@code shin - thigh}, foot pitch {@code -shin} and roll
     * {@code roll}), where its hip, knee and ankle stand, and how far its foot is lifted between bays (0 to 1).
     */
    public record Leg(float thigh, float shin, float roll, Vec3 hip, Vec3 knee, Vec3 ankle, float lift) {
    }

    /** Both legs, and how far his root is lowered so they reach (rig pixels). */
    public record Solve(float lower, Leg left, Leg right) {
        public Leg leg(int i) {
            return i == 0 ? left : right;
        }
    }

    /**
     * Moves {@code s} ({@link #TRACK} slots) on to this tick's synced feet, once a tick, and eases each foot's lift
     * toward how fast it is moving. The client and the server track the same synced values the same way.
     */
    public static void track(float[] s, Vector3f feet, int tick) {
        if (s[6] == tick) return;
        s[0] = s[2];
        s[1] = s[3];
        s[2] = feet.x;
        s[3] = feet.y;
        for (int f = 0; f < 2; f++) {
            float lift = Mth.clamp(Math.abs(s[2 + f] - s[f]) / STEP_SPEED, 0.0F, 1.0F);
            s[4 + f] = Mth.lerp(0.5F, s[4 + f], lift);
        }
        s[6] = tick;
    }

    /**
     * His legs as they stand now, {@code partial} of the way into this tick, from the feet tracked in {@code s}, with
     * the clip's own move of his hips ({@code hipsUp}, {@code hipsAhead}, rig pixels) that the legs reach from.
     */
    public static Solve stand(KaplanEntity him, float[] s, float partial, float hipsUp, float hipsAhead) {
        track(s, him.feet(), him.tickCount);
        float yaw = Mth.rotLerp(partial, him.yBodyRotO, him.yBodyRot) * Mth.DEG_TO_RAD;
        float sin = Mth.sin(yaw), cos = Mth.cos(yaw);
        float[] ahead = new float[2], left = new float[2];
        for (int f = 0; f < 2; f++) {
            float dx = f == 0 ? -KaplanEntity.FOOT_X : KaplanEntity.FOOT_X;
            float dz = Mth.lerp(partial, s[f], s[2 + f]);
            left[f] = (dx * cos + dz * sin) * PX;
            ahead[f] = (-dx * sin + dz * cos) * PX - hipsAhead;
        }
        return solve(left, ahead, new float[]{s[4], s[5]}, hipsUp);
    }

    /**
     * Both legs to feet {@code left} and {@code ahead} of his hips (rig pixels, by the stride's foot: 0 its left, 1 its
     * right), each lifted by {@code lift} (0 to 1) of {@link #LIFT}; the model's left leg takes the foot further left.
     */
    static Solve solve(float[] left, float[] ahead, float[] lift, float hipsUp) {
        float hip = HIP + hipsUp;
        int leftFoot = left[0] >= left[1] ? 0 : 1;
        float most = (THIGH + SHIN) * STRETCH;
        float drop = 0.0F;
        for (int leg = 0; leg < 2; leg++) {
            int f = leg == 0 ? leftFoot : 1 - leftFoot;
            float side = left[f] - hipX(leg);
            float reachable = most * most - ahead[f] * ahead[f] - side * side;
            float high = reachable > 0 ? Mth.sqrt(reachable) : 0.0F;
            drop = Math.max(drop, hip - ANKLE - lift[f] * LIFT - high);
        }
        float lower = Math.max(0.0F, drop);
        float hipY = hip - lower;
        Leg[] legs = new Leg[2];
        for (int leg = 0; leg < 2; leg++) {
            int f = leg == 0 ? leftFoot : 1 - leftFoot;
            float side = left[f] - hipX(leg);
            float down = hipY - ANKLE - lift[f] * LIFT;
            legs[leg] = reach(new Vec3(hipX(leg), hipY, 0.0), ahead[f], side, down, lift[f]);
        }
        return new Solve(lower, legs[0], legs[1]);
    }

    private static float hipX(int leg) {
        return leg == 0 ? HIP_X : -HIP_X;
    }

    /**
     * One leg from {@code hip} to a foot {@code ahead} pixels ahead of it, {@code side} to its left and {@code down}
     * below, splayed toward the foot: the knee bends forward, the foot is set level.
     */
    private static Leg reach(Vec3 hip, float ahead, float side, float down, float lift) {
        float roll = (float) Math.atan2(side, down);
        float length = Mth.sqrt(down * down + side * side);
        float rise = -length;
        float d = Mth.clamp(Mth.sqrt(ahead * ahead + rise * rise), Math.abs(THIGH - SHIN) + 1.0E-3F, THIGH + SHIN - 1.0E-3F);
        float base = (float) Math.atan2(rise, ahead);
        float inner = (float) Math.acos(Mth.clamp((THIGH * THIGH + d * d - SHIN * SHIN) / (2 * THIGH * d), -1.0F, 1.0F));
        float a1 = base + inner;
        float kx = THIGH * Mth.cos(a1), ky = THIGH * Mth.sin(a1);
        float a2 = (float) Math.atan2(rise - ky, ahead - kx);
        float ax = kx + SHIN * Mth.cos(a2), ay = ky + SHIN * Mth.sin(a2);
        // The leg's plane: ahead, and "up" rolled toward the foot (a rise of -length reaches it).
        double ux = length > 1.0E-4F ? -side / length : 0.0, uy = length > 1.0E-4F ? down / length : 1.0;
        Vec3 knee = hip.add(ux * ky, uy * ky, kx);
        Vec3 ankle = hip.add(ux * ay, uy * ay, ax);
        // The file's pitch of a bone hanging at angle a above level is -(a + 90 degrees); GeckoLib's is its negative.
        return new Leg(a1 + Mth.HALF_PI, a2 + Mth.HALF_PI, roll, hip, knee, ankle, lift);
    }

    /**
     * Server ({@link KaplanParts#SPEC}'s solver): on his feet, his thigh and shin hitboxes stand on the solved legs and
     * the rest of him is lowered with his root. The clip's own move of his hips is left out here (a gathering dip or a
     * lunge's few pixels), so the legs' boxes may sit that much off the drawn bones while it plays.
     */
    static Vec3 solver(Mob boss, String bone, Vec3 posed) {
        if (!(boss instanceof KaplanEntity him) || him.mode() != KaplanEntity.Mode.STAND || him.deathTime > 0) return posed;
        Solve solve = stand(him, him.stride().drawn, 1.0F, 0.0F, 0.0F);
        for (int i = 0; i < 2; i++) {
            String side = i == 0 ? "left_" : "right_";
            Leg leg = solve.leg(i);
            if (bone.equals(side + "thigh")) return mid(leg.hip(), leg.knee());
            if (bone.equals(side + "shin")) return mid(leg.knee(), leg.ankle());
        }
        return posed.subtract(0.0, solve.lower() / PX, 0.0);
    }

    private static Vec3 mid(Vec3 a, Vec3 b) {
        return a.add(b).scale(0.5 / PX);
    }
}

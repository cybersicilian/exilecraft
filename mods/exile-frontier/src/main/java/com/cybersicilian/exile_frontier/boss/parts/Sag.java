package com.cybersicilian.exile_frontier.boss.parts;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * How a many-legged body hangs on the legs it has left (#2737, after #2735's biped fall): a spider, a woodlouse, a
 * walker that doesn't {@link Limbs.Builder#kneels kneel}. Each leg is placed by its hip in the model (its zone's bone):
 * which side it is on and whether it is a front or a back leg.
 * <ul>
 *   <li>Legs lost on one side <b>list</b> the body to that side, {@link #LIST} degrees at most with that side's legs all
 *   but gone; front legs lost pitch its nose down, back legs its tail ({@link #PITCH}).</li>
 *   <li>Every leg lost <b>sags</b> it toward the floor: with {@link #BELLY} of its legs gone its lowest corner rests on
 *   the floor, on its belly.</li>
 *   <li>Every leg on one side lost (and some left on the other) <b>rolls</b> it onto that side, {@link #ROLLED} degrees,
 *   resting on the floor.</li>
 * </ul>
 * The drop is worked out from the model, not guessed: its body's cubes (every bone but the legs) turned by the list and
 * the pitch, and lowered by the sag's share of the height its lowest corner then stands at. The body is turned whole on
 * every client and on the server's hitboxes alike ({@link Pose#apply}, {@link Gait#turn}), and the planted-foot IK
 * ({@code client.legs.Gait}) builds its frame through the same turn, so the feet it has left stay where they stand while
 * the body sinks and drags over them. A body with fewer than {@link #MANY} legs only leans, as it always has
 * ({@link Limbs#LEAN} a leg); one that kneels doesn't sag at all (it hobbles and falls: {@link Gait}).
 */
public final class Sag {
    /** Degrees a side's legs, all lost but for the roll, list the body; front against back legs pitch it. */
    public static final float LIST = 20.0F, PITCH = 10.0F;
    /** Degrees a body rolls onto the side it has lost every leg on. */
    public static final float ROLLED = 35.0F;
    /** The share of its legs lost that lays it on its belly. */
    public static final float BELLY = 0.5F;
    /** The fewest legs a body sags on; with fewer it only leans. */
    public static final int MANY = 4;
    /** The share of the way to its new pose a body sinks each tick ({@link Gait#sag}). */
    public static final float EASE = 0.12F;
    private static final Map<ResourceLocation, Frame> FRAMES = new ConcurrentHashMap<>();

    private Sag() {
    }

    /**
     * The body's turn: {@code roll} degrees about its length (+ lifts its +x side, GeckoLib's space), {@code pitch}
     * degrees nose down, lowered {@code drop} model pixels; {@code rests} when its body lies on the floor (on its belly or
     * its side), dragged as it goes.
     */
    public record Pose(float roll, float pitch, float drop, boolean rests) {
        public static final Pose NONE = new Pose(0.0F, 0.0F, 0.0F, false);

        public boolean none() {
            return roll == 0.0F && pitch == 0.0F && drop == 0.0F;
        }

        /** {@code t} of the way from this to {@code to}; once close, {@code to} itself. */
        public Pose toward(Pose to, float t) {
            if (Math.abs(to.roll - roll) + Math.abs(to.pitch - pitch) + Math.abs(to.drop - drop) < 0.01F) return to;
            return new Pose(Mth.lerp(t, roll, to.roll), Mth.lerp(t, pitch, to.pitch), Mth.lerp(t, drop, to.drop), to.rests);
        }

        /**
         * {@code v} (model blocks, GeckoLib's space: y up, front -z) as the turned body puts it: pitched about x, rolled
         * about z, lowered; as the renderer turns the drawn body after its yaw.
         */
        public Vec3 apply(Vec3 v) {
            float a = -pitch * Mth.DEG_TO_RAD, ca = Mth.cos(a), sa = Mth.sin(a);
            double y = v.y * ca - v.z * sa, z = v.y * sa + v.z * ca;
            float r = roll * Mth.DEG_TO_RAD, cr = Mth.cos(r), sr = Mth.sin(r);
            double x = v.x * cr - y * sr;
            y = v.x * sr + y * cr;
            return new Vec3(x, y - drop / 16.0, z);
        }
    }

    /** A leg's hip: its zone, its side (+1 on GeckoLib's +x, -1, 0 on the middle) and end (-1 front, +1 back, 0). */
    private record Hip(String zone, int side, int end) {}

    /** A model's hips and its body's cubes (GeckoLib pixels: x turned from Bedrock's). */
    private record Frame(List<Hip> hips, List<AABB> body) {}

    /** The pose {@code parted} is drawn in this frame: its gait's, eased; or, with no gait, the one its legs give it. */
    public static Pose pose(Parted parted, float partial) {
        Gait gait = parted.gait();
        return gait != null ? gait.sag(partial) : target(parted);
    }

    /** The pose its lost legs leave it in, at once. */
    public static Pose target(Parted parted) {
        Limbs limbs = parted.limbs();
        if (limbs.kneels()) return Pose.NONE;
        BossParts parts = parted.parts();
        Frame frame = FRAMES.computeIfAbsent(parts.spec().model(), model -> frame(model, limbs));
        int[] total = new int[3], lost = new int[3];
        int front = 0, frontLost = 0, back = 0, backLost = 0, gone = 0;
        for (Hip hip : frame.hips()) {
            boolean broken = parts.broken(hip.zone());
            total[hip.side() + 1]++;
            if (broken) {
                lost[hip.side() + 1]++;
                gone++;
            }
            if (hip.end() < 0) {
                front++;
                if (broken) frontLost++;
            } else if (hip.end() > 0) {
                back++;
                if (broken) backLost++;
            }
        }
        if (gone == 0) return Pose.NONE;
        int all = frame.hips().size();
        if (all < MANY) { // a few legs: it only leans toward the side it lost them on
            float lean = Limbs.LEAN * (lost[0] - lost[2]);
            return new Pose(Mth.clamp(lean, -Limbs.MOST_LEAN, Limbs.MOST_LEAN), 0.0F, 0.0F, false);
        }
        boolean onPlus = total[2] > 0 && lost[2] == total[2] && lost[0] < total[0];
        boolean onMinus = total[0] > 0 && lost[0] == total[0] && lost[2] < total[2];
        float roll = onPlus ? -ROLLED : onMinus ? ROLLED : LIST * (share(lost[0], total[0]) - share(lost[2], total[2]));
        float pitch = PITCH * (share(frontLost, front) - share(backLost, back));
        float sag = onPlus || onMinus ? 1.0F : Math.min(1.0F, gone / (float) all / BELLY);
        return new Pose(roll, pitch, sag * lowest(frame.body(), roll, pitch), sag >= 1.0F);
    }

    private static float share(int lost, int of) {
        return of == 0 ? 0.0F : lost / (float) of;
    }

    /** Model pixels above the floor the lowest corner of the body's cubes stands once turned (unlowered). */
    private static float lowest(List<AABB> body, float roll, float pitch) {
        if (body.isEmpty()) return 0.0F;
        Pose turn = new Pose(roll, pitch, 0.0F, false);
        double low = Double.MAX_VALUE;
        for (AABB box : body) {
            for (int i = 0; i < 8; i++) {
                Vec3 corner = new Vec3((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY,
                        (i & 4) == 0 ? box.minZ : box.maxZ);
                low = Math.min(low, turn.apply(corner).y);
            }
        }
        return (float) low;
    }

    /** The model's hips (each leg zone's bone) and its body's cubes, from its rig; none while it isn't shipped. */
    private static Frame frame(ResourceLocation model, Limbs limbs) {
        BedrockRig rig = BedrockRig.get(model);
        if (rig == null) return new Frame(List.of(), List.of());
        List<Hip> hips = new ArrayList<>();
        Set<String> legs = new HashSet<>();
        for (Limbs.Loss loss : limbs.losses()) {
            if (loss.kind() != Limbs.Kind.LEG) continue;
            BedrockRig.Bone bone = rig.bone(loss.zone());
            if (bone == null) continue;
            legs.add(loss.zone());
            double x = -bone.pivot().x, z = bone.pivot().z; // GeckoLib's x is Bedrock's turned
            hips.add(new Hip(loss.zone(), Math.abs(x) < 0.5 ? 0 : x > 0 ? 1 : -1, Math.abs(z) < 0.5 ? 0 : z < 0 ? -1 : 1));
        }
        List<AABB> body = new ArrayList<>();
        for (AABB box : rig.boxes(legs)) body.add(new AABB(-box.maxX, box.minY, box.minZ, -box.minX, box.maxY, box.maxZ));
        return new Frame(List.copyOf(hips), List.copyOf(body));
    }
}

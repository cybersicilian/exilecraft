package com.cybersicilian.exile_frontier.client.legs;

import com.cybersicilian.exile_frontier.boss.parts.BodyTurn;
import com.cybersicilian.exile_frontier.boss.parts.Parted;
import com.cybersicilian.exile_frontier.boss.parts.Sag;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;

/**
 * Where a many-legged GeckoLib creature's feet stand, frame by frame, and the {@link LegIk} that bends its legs to
 * them. A foot stays planted where it last stood while the body moves over it. Once it lags more than a stride behind
 * its rest spot it steps, in two alternating sets (a spider's gait: L1 R2 L3 R4, then the others), lifting off the
 * surface in an arc. A rest spot is found by probing along the body's own down, so feet land on a floor, a wall or a
 * ceiling alike, and on uneven stone; with nothing under it a leg reaches for its rest spot in the air.
 *
 * <p>The body's frame is rebuilt as GeckoLib's entity renderer draws it: position, the entity's scale, its
 * {@link BodyTurn}, the body yaw (180 - yaw about Y), GeckoLib's 0.01 lift, then the bones from the root down to the
 * legs' parent, with a parted body's sag on its lost legs ({@link Sag}) after the yaw, so the feet it has left stay
 * planted while the body sinks and lists over them. Client only. Call {@link #pose} from the model's {@code setCustomAnimations}, after the clips; its
 * weight blends the planted legs over the clips' pose (0 leaves the clips alone: a leap, a fall, a gesture).
 */
public final class Gait {
    /**
     * A creature's legs.
     *
     * @param names each leg's bone prefix ({@code leg_l1}: {@code leg_l1_femur}, {@code _tibia}, {@code _tip})
     * @param firstSet the legs that step together first; the rest are the other set
     * @param body the bone the legs hang from
     * @param glint how far each leg's last cube runs past its {@code _glint} pivot, pixels; for one-bone legs (no
     *     {@code _femur}, {@link LegIk}) each leg's whole length
     * @param stride how far, in blocks at scale 1, a foot may lag its rest spot before it steps
     * @param stepTicks how long a step takes
     * @param lift how high a step lifts the foot off the surface, blocks
     */
    public record Legs(List<String> names, Set<String> firstSet, String body, float glint, double stride, int stepTicks,
            double lift) {
    }

    private static final Map<LivingEntity, Gait> GAITS = new WeakHashMap<>();

    private static final class Foot {
        Vec3 planted;
        Vec3 from = Vec3.ZERO;
        Vec3 to = Vec3.ZERO;
        float start = Float.NaN;

        Foot(Vec3 planted) {
            this.planted = planted;
        }

        boolean stepping() {
            return !Float.isNaN(start);
        }
    }

    private final Map<String, Foot> feet = new HashMap<>();
    private float weight;
    private float last = Float.NaN;
    private boolean firstNext = true;

    private Gait() {
    }

    /** Plants {@code mob}'s legs, {@code planted} 0 (the clips' pose) to 1 (on their feet), eased over a few ticks. */
    public static void pose(GeoModel<?> model, LivingEntity mob, float partial, Legs legs, float planted) {
        GAITS.computeIfAbsent(mob, m -> new Gait()).run(model, mob, partial, legs, planted);
    }

    private void run(GeoModel<?> model, LivingEntity mob, float partial, Legs legs, float planted) {
        float now = mob.tickCount + partial;
        float dt = Float.isNaN(last) ? 1.0F : Mth.clamp(now - last, 0.0F, 5.0F);
        last = now;
        weight += (planted - weight) * Math.min(1.0F, dt * 0.3F);
        if (weight < 0.01F) {
            feet.clear(); // off its feet: they plant afresh when it lands
            return;
        }
        List<GeoBone> chain = chain(model, legs.body());
        if (chain.isEmpty()) return;
        Vec3 origin = new Vec3(Mth.lerp(partial, mob.xo, mob.getX()), Mth.lerp(partial, mob.yo, mob.getY()),
                Mth.lerp(partial, mob.zo, mob.getZ()));
        Matrix4f bodyToWorld = frame(mob, partial).mul(LegIk.chain(chain)); // relative to origin, pixels in
        Matrix4f worldToBody = new Matrix4f(bodyToWorld).invert();
        Vector3f upF = bodyToWorld.transformDirection(new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
        Vec3 up = new Vec3(upF.x, upF.y, upF.z);
        double scale = mob.getScale();
        double stride = legs.stride() * scale;

        Map<String, LegIk.Leg> measured = new HashMap<>();
        Map<String, Vec3> rest = new HashMap<>();
        for (String name : legs.names()) {
            LegIk.Leg leg = LegIk.measure(model, name, legs.glint());
            if (leg == null) continue;
            measured.put(name, leg);
            Vector3f home = bodyToWorld.transformPosition(new Vector3f(leg.home()));
            rest.put(name, probe(mob.level(), origin.add(home.x, home.y, home.z), up, scale));
        }
        step(now, rest, legs, stride);
        for (Map.Entry<String, LegIk.Leg> e : measured.entrySet()) {
            Vec3 at = at(feet.get(e.getKey()), now, up, legs).subtract(origin);
            Vector3f local = worldToBody.transformPosition(new Vector3f((float) at.x, (float) at.y, (float) at.z));
            LegIk.reach(model, e.getValue(), local, weight);
        }
    }

    /** Plants new feet, ends finished steps, and starts the set that lags most once no foot is in the air. */
    private void step(float now, Map<String, Vec3> rest, Legs legs, double stride) {
        boolean anyStepping = false;
        double lagFirst = 0.0, lagSecond = 0.0;
        for (Map.Entry<String, Vec3> e : rest.entrySet()) {
            Foot foot = feet.get(e.getKey());
            if (foot == null || foot.planted.distanceTo(e.getValue()) > stride * 4.0) {
                feet.put(e.getKey(), new Foot(e.getValue())); // new, or left far behind (a teleport): stands there at once
                continue;
            }
            if (foot.stepping()) {
                foot.to = e.getValue(); // the body moves on during the step: the foot aims where it rests now
                if (now - foot.start >= legs.stepTicks()) {
                    foot.planted = foot.to;
                    foot.start = Float.NaN;
                } else {
                    anyStepping = true;
                }
            }
            double lag = foot.planted.distanceTo(e.getValue());
            if (legs.firstSet().contains(e.getKey())) lagFirst = Math.max(lagFirst, lag);
            else lagSecond = Math.max(lagSecond, lag);
        }
        if (anyStepping || Math.max(lagFirst, lagSecond) <= stride) return;
        boolean first = lagFirst > stride && lagSecond > stride ? firstNext : lagFirst > stride;
        firstNext = !first;
        for (Map.Entry<String, Vec3> e : rest.entrySet()) {
            Foot foot = feet.get(e.getKey());
            if (legs.firstSet().contains(e.getKey()) != first || foot.planted.distanceTo(e.getValue()) < stride * 0.3) continue;
            foot.from = foot.planted;
            foot.to = e.getValue();
            foot.start = now;
        }
    }

    /** Where {@code foot} is now: planted, or partway through its step, lifted off the surface in an arc. */
    private static Vec3 at(Foot foot, float now, Vec3 up, Legs legs) {
        if (!foot.stepping()) return foot.planted;
        float u = Mth.clamp((now - foot.start) / legs.stepTicks(), 0.0F, 1.0F);
        double eased = u * u * (3.0F - 2.0F * u);
        return foot.from.lerp(foot.to, eased).add(up.scale(Math.sin(Math.PI * u) * legs.lift()));
    }

    /** The surface under a foot's rest spot along the body's down, or the spot itself with nothing there. */
    private static Vec3 probe(Level level, Vec3 home, Vec3 up, double scale) {
        Vec3 from = home.add(up.scale(1.0 * scale));
        Vec3 to = home.subtract(up.scale(2.0 * scale));
        BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                CollisionContext.empty()));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : home;
    }

    /** The model's frame as the entity renderer sets it, from the entity's position, in pixels. */
    private static Matrix4f frame(LivingEntity mob, float partial) {
        float scale = mob.getScale();
        Matrix4f m = new Matrix4f().scale(scale);
        if (mob instanceof BodyTurn turn) {
            Vec3 f = turn.bodyFooting(partial);
            m.translate((float) f.x / scale, (float) f.y / scale, (float) f.z / scale).rotate(turn.bodyTurn(partial));
        }
        float yaw = Mth.rotLerp(partial, mob.yBodyRotO, mob.yBodyRot);
        m.rotateY((180.0F - yaw) * Mth.DEG_TO_RAD);
        if (mob instanceof Parted parted) { // its lost legs hang its body as the renderer draws it (#2737)
            Sag.Pose hang = Sag.pose(parted, partial);
            if (!hang.none()) m.translate(0.0F, -hang.drop() / 16.0F, 0.0F).rotateZ(hang.roll() * Mth.DEG_TO_RAD)
                    .rotateX(-hang.pitch() * Mth.DEG_TO_RAD);
        }
        return m.translate(0.0F, 0.01F, 0.0F).scale(1.0F / 16.0F);
    }

    /** The bones from the root down to {@code body}, root first; empty if the model has no such bone. */
    private static List<GeoBone> chain(GeoModel<?> model, String body) {
        List<GeoBone> out = new ArrayList<>();
        for (GeoBone b = model.getBone(body).orElse(null); b != null; b = b.getParent()) out.addFirst(b);
        return out;
    }
}

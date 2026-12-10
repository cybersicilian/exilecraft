package com.cybersicilian.exile_frontier.client.legs;

import java.util.List;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;

/**
 * Three-bone leg reach for a GeckoLib model whose legs are built along -z (femur, tibia, tip, each a child of the last,
 * every leg's root a child of one body bone): given where a foot should stand, in the model's own space, it turns the
 * femur to face it (yaw), bends femur and tibia so the knee rises and the tibia's end reaches the ankle, and stands the
 * tip on the spot at a set pitch, so the leg looks planted however the body is turned. Everything is GeckoLib's
 * internal space: model pixels with x mirrored, rotations radians applied Z, Y, then X ({@code RenderUtil}).
 *
 * <p>Lengths and the rest stance are read from the baked bones: femur to tibia pivot, tibia to tip pivot, and the
 * tip's own length (to its glint's far end). {@link Gait} decides where each foot stands.
 *
 * <p>A small creature's leg may be one bone, a stick with no knee (a splinterling's {@code leg_l1}): it has no
 * {@code _femur}, and it is aimed at its foot instead of bent to it ({@link Leg#stick}).
 */
public final class LegIk {
    /**
     * One leg: its bones' names, measured lengths (pixels) and its foot's rest spot (model space, on the ground). A
     * one-bone leg has only {@code femur} (the bone itself, {@code upper} its length); {@code tibia} and {@code tip}
     * are null.
     */
    public record Leg(String femur, String tibia, String tip, float upper, float lower, float foot, Vector3f home) {
        /** Whether this is a one-bone leg, aimed rather than bent. */
        public boolean stick() {
            return tibia == null;
        }
    }

    /** The tip's pitch when planted: steeply down, a little forward, as a spider's last segment stands. */
    static final float TIP_PITCH = -1.25F;

    private LegIk() {
    }

    /**
     * Measures leg {@code name} ({@code leg_l1} → {@code leg_l1_femur}, {@code _tibia}, {@code _tip}, {@code _glint}) in
     * {@code model}, or null if its bones are missing. Its home is where the rest pose stands its foot, dropped to y 0
     * (the model's ground). {@code glintLength} is how far the glint's cube runs past its pivot, in pixels. With no
     * {@code _femur}, a bone named {@code name} itself is a one-bone leg, and {@code glintLength} is its whole length.
     */
    public static Leg measure(GeoModel<?> model, String name, float glintLength) {
        GeoBone femur = model.getBone(name + "_femur").orElse(null);
        if (femur == null) return stick(model, name, glintLength);
        GeoBone tibia = model.getBone(name + "_tibia").orElse(null);
        GeoBone tip = model.getBone(name + "_tip").orElse(null);
        GeoBone glint = model.getBone(name + "_glint").orElse(null);
        if (femur == null || tibia == null || tip == null) return null;
        float upper = distance(femur, tibia);
        float lower = distance(tibia, tip);
        float foot = (glint != null ? distance(tip, glint) : 8.0F) + glintLength;
        // The rest pose's reach, in the leg's plane: each bone's pitch summed down the chain.
        float p1 = femur.getInitialSnapshot().getRotX();
        float p2 = p1 + tibia.getInitialSnapshot().getRotX();
        float p3 = p2 + tip.getInitialSnapshot().getRotX();
        float reach = upper * Mth.cos(p1) + lower * Mth.cos(p2) + foot * Mth.cos(p3);
        float yaw = femur.getInitialSnapshot().getRotY();
        Vector3f home = new Vector3f(femur.getPivotX() - Mth.sin(yaw) * reach, 0.0F, femur.getPivotZ() - Mth.cos(yaw) * reach);
        return new Leg(name + "_femur", name + "_tibia", name + "_tip", upper, lower, foot, home);
    }

    /** A one-bone leg {@code length} pixels long, its rest spot where its rest pose points, dropped to y 0. */
    private static Leg stick(GeoModel<?> model, String name, float length) {
        GeoBone bone = model.getBone(name).orElse(null);
        if (bone == null) return null;
        float reach = length * Mth.cos(bone.getInitialSnapshot().getRotX());
        float yaw = bone.getInitialSnapshot().getRotY();
        Vector3f home = new Vector3f(bone.getPivotX() - Mth.sin(yaw) * reach, 0.0F, bone.getPivotZ() - Mth.cos(yaw) * reach);
        return new Leg(name, null, null, length, 0.0F, 0.0F, home);
    }

    private static float distance(GeoBone a, GeoBone b) {
        return Vector3f.distance(a.getPivotX(), a.getPivotY(), a.getPivotZ(), b.getPivotX(), b.getPivotY(), b.getPivotZ());
    }

    /**
     * The transform from the body bone's frame to the model's: each of {@code chain}'s bones (root first, the legs'
     * parent last) as GeckoLib applies it, offset, then turned about its pivot.
     */
    public static Matrix4f chain(List<GeoBone> chain) {
        Matrix4f m = new Matrix4f();
        for (GeoBone b : chain) {
            m.translate(-b.getPosX(), b.getPosY(), b.getPosZ())
                    .translate(b.getPivotX(), b.getPivotY(), b.getPivotZ())
                    .rotateZ(b.getRotZ()).rotateY(b.getRotY()).rotateX(b.getRotX())
                    .scale(b.getScaleX(), b.getScaleY(), b.getScaleZ())
                    .translate(-b.getPivotX(), -b.getPivotY(), -b.getPivotZ());
        }
        return m;
    }

    /**
     * Bends {@code leg} so its foot stands on {@code foot} (the body bone's frame, pixels), blended {@code weight} (0 the
     * clip's pose, 1 planted) over whatever pose the clips gave it this frame.
     */
    public static void reach(GeoModel<?> model, Leg leg, Vector3f foot, float weight) {
        GeoBone femur = model.getBone(leg.femur()).orElse(null);
        if (femur == null || weight <= 0.0F) return;
        float dx = foot.x - femur.getPivotX();
        float dy = foot.y - femur.getPivotY();
        float dz = foot.z - femur.getPivotZ();
        float flat = Mth.sqrt(dx * dx + dz * dz);
        // The leg's plane faces the foot: a leg built along -z, turned about y, points along (-sin yaw, -cos yaw).
        float yaw = flat > 1.0E-3F ? (float) Mth.atan2(-dx, -dz) : femur.getRotY();
        if (leg.stick()) { // one bone: it points at the foot, its end on or near the spot
            set(femur, (float) Mth.atan2(dy, flat), yaw, weight);
            return;
        }
        GeoBone tibia = model.getBone(leg.tibia()).orElse(null);
        GeoBone tip = model.getBone(leg.tip()).orElse(null);
        if (tibia == null || tip == null) return;
        // In the plane: h out from the hip, v up. The tip stands at a set pitch, so the ankle is behind and above it.
        float ankleH = flat - leg.foot() * Mth.cos(TIP_PITCH);
        float ankleV = dy - leg.foot() * Mth.sin(TIP_PITCH);
        float d = Mth.clamp(Mth.sqrt(ankleH * ankleH + ankleV * ankleV),
                Math.abs(leg.upper() - leg.lower()) + 0.01F, leg.upper() + leg.lower() - 0.01F);
        float toAnkle = (float) Mth.atan2(ankleV, ankleH);
        float cosKnee = (leg.upper() * leg.upper() + d * d - leg.lower() * leg.lower()) / (2.0F * leg.upper() * d);
        float femurPitch = toAnkle + (float) Math.acos(Mth.clamp(cosKnee, -1.0F, 1.0F)); // the knee bends up
        float kneeH = leg.upper() * Mth.cos(femurPitch);
        float kneeV = leg.upper() * Mth.sin(femurPitch);
        float tibiaPitch = (float) Mth.atan2(ankleV - kneeV, ankleH - kneeH);
        set(femur, femurPitch, yaw, weight);
        set(tibia, tibiaPitch - femurPitch, 0.0F, weight);
        set(tip, TIP_PITCH - tibiaPitch, 0.0F, weight);
    }

    private static void set(GeoBone bone, float pitch, float yaw, float weight) {
        bone.setRotX(bone.getRotX() + Mth.wrapDegrees((pitch - bone.getRotX()) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD * weight);
        bone.setRotY(bone.getRotY() + Mth.wrapDegrees((yaw - bone.getRotY()) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD * weight);
        bone.setRotZ(bone.getRotZ() * (1.0F - weight));
    }
}

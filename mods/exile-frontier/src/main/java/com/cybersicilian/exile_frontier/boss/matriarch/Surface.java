package com.cybersicilian.exile_frontier.boss.matriarch;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The surface a climbing creature clings to, named by the way that surface faces: {@link Direction#UP} a floor,
 * {@link Direction#DOWN} a ceiling, a side a wall. A body standing on it is a floor-standing body turned so its up is
 * the surface's normal, standing on its {@link #footing}: the point where its axis-aligned box meets the surface (the
 * box's bottom, its top, or the middle of the side against the wall). Its yaw is a heading on the surface's own
 * plane, in that turned frame. Shared by the server (movement, hitboxes) and the client (the model's turn, its feet),
 * through {@code BodyTurn}.
 */
public final class Surface {
    private Surface() {
    }

    /** The turn that stands a floor-standing body on {@code face}. A new quaternion each call. */
    public static Quaternionf rotation(Direction face) {
        float quarter = (float) Math.PI / 2.0F;
        return switch (face) {
            case UP -> new Quaternionf();
            case DOWN -> new Quaternionf().rotationX((float) Math.PI);
            case EAST -> new Quaternionf().rotationZ(-quarter);
            case WEST -> new Quaternionf().rotationZ(quarter);
            case SOUTH -> new Quaternionf().rotationX(quarter);
            case NORTH -> new Quaternionf().rotationX(-quarter);
        };
    }

    /** The surface's normal: out of it, toward the body clinging to it. */
    public static Vec3 normal(Direction face) {
        return Vec3.atLowerCornerOf(face.getNormal());
    }

    /** The heading (degrees, the body's yaw) that faces world direction {@code dir} on {@code face}; NaN along the normal. */
    public static float yaw(Direction face, Vec3 dir) {
        Vector3f local = rotation(face).transformInverse(new Vector3f((float) dir.x, (float) dir.y, (float) dir.z));
        if (local.x * local.x + local.z * local.z < 1.0E-6F) return Float.NaN;
        return (float) (Mth.atan2(-local.x, local.z) * Mth.RAD_TO_DEG);
    }

    /** The world direction a body on {@code face} heading {@code yaw} faces. */
    public static Vec3 forward(Direction face, float yaw) {
        Vec3 flat = Vec3.directionFromRotation(0.0F, yaw);
        return turn(rotation(face), flat);
    }

    /** The middle of the entity's box, the point its turn is about. */
    public static Vec3 centre(Entity entity) {
        return entity.position().add(0.0, entity.getBbHeight() / 2.0, 0.0);
    }

    /**
     * Where a body on {@code face} stands, from its entity's position: the middle of its box's side that meets the
     * surface. Zero on a floor.
     */
    public static Vec3 footing(Direction face, double width, double height) {
        return switch (face) {
            case UP -> Vec3.ZERO;
            case DOWN -> new Vec3(0.0, height, 0.0);
            default -> new Vec3(0.0, height / 2.0, 0.0).subtract(normal(face).scale(width / 2.0));
        };
    }

    /** How far the box reaches from its middle toward {@code face}'s surface: half its height or half its width. */
    public static double reach(Entity entity, Direction face) {
        return (face.getAxis() == Direction.Axis.Y ? entity.getBbHeight() : entity.getBbWidth()) / 2.0;
    }

    /**
     * A point on a body clinging to {@code face}: {@code ahead} blocks along its heading and {@code up} blocks off the
     * surface, as its model would carry it.
     */
    public static Vec3 point(Entity entity, Direction face, float yaw, double ahead, double up) {
        return entity.position().add(footing(face, entity.getBbWidth(), entity.getBbHeight()))
                .add(forward(face, yaw).scale(ahead)).add(normal(face).scale(up));
    }

    /** {@code v} turned by {@code q}. */
    public static Vec3 turn(Quaternionf q, Vec3 v) {
        Vector3f out = q.transform(new Vector3f((float) v.x, (float) v.y, (float) v.z));
        return new Vec3(out.x, out.y, out.z);
    }

    /** {@code v} with its part along {@code normal} taken off: what is left lies on the surface's plane. */
    public static Vec3 flatten(Vec3 v, Vec3 normal) {
        return v.subtract(normal.scale(v.dot(normal)));
    }
}

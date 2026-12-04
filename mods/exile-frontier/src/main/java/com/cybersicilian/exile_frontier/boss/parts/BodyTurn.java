package com.cybersicilian.exile_frontier.boss.parts;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * A mob whose whole body is turned off upright: a spider on a wall or a ceiling, a beast rolled onto its back. Its
 * model is drawn turned ({@code BossGeoRenderer}) and its hitboxes stand turned the same way ({@link BossParts}).
 * The body is first turned by its body yaw as usual; then this turn is applied, about the entity's position, and the
 * result is shifted by its footing. A model clip that turns the root (a hang) still plays inside both.
 *
 * <p>An entity's box stays axis-aligned, so the footing says where the turned body's feet plane meets that box: zero
 * standing, the box's top for a ceiling, the middle of the box's side for a wall.
 */
public interface BodyTurn {
    /** The turn this frame ({@code partial} 1 on the server): identity while upright. */
    Quaternionf bodyTurn(float partial);

    /** Where the turned body's feet stand, from the entity's position, in blocks: zero while upright. */
    Vec3 bodyFooting(float partial);

    /** {@code off}, an offset from an upright body's feet already turned by its yaw, as the turned body puts it. */
    static Vec3 apply(Object mob, Vec3 off, float partial) {
        if (!(mob instanceof BodyTurn turn)) return off;
        org.joml.Vector3f v = turn.bodyTurn(partial).transform(new org.joml.Vector3f((float) off.x, (float) off.y, (float) off.z));
        return turn.bodyFooting(partial).add(v.x, v.y, v.z);
    }
}

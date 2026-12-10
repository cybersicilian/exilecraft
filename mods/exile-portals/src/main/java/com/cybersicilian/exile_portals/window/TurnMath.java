package com.cybersicilian.exile_portals.window;

import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.Turn;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * What a {@link Turn} does to vectors and to a player's look. Every turn is a rotation (NONE, the half turn FLIP about
 * the east-west axis, quarter turns about the vertical axis), never a mirror, so a player comes out unmirrored.
 * Yaw turns are counter-clockwise seen from above: +x goes to -z. Minecraft's yaw grows clockwise, so they lower it.
 */
public final class TurnMath {
    private TurnMath() {
    }

    /** {@code v} carried through the turn, as a direction (no translation). */
    public static Vec3 apply(Turn turn, Vec3 v) {
        return switch (turn) {
            case NONE -> v;
            case FLIP -> new Vec3(v.x, -v.y, -v.z);
            case YAW_90 -> new Vec3(v.z, v.y, -v.x);
            case YAW_180 -> new Vec3(-v.x, v.y, -v.z);
            case YAW_270 -> new Vec3(-v.z, v.y, v.x);
        };
    }

    /** The turn that undoes {@code turn}. */
    public static Turn inverse(Turn turn) {
        return switch (turn) {
            case YAW_90 -> Turn.YAW_270;
            case YAW_270 -> Turn.YAW_90;
            default -> turn;
        };
    }

    /** The yaw a player faces after the turn. */
    public static float yaw(Turn turn, float yaw) {
        return switch (turn) {
            case NONE -> yaw;
            case FLIP -> Mth.wrapDegrees(180F - yaw);
            default -> Mth.wrapDegrees(yaw - turn.yawDegrees());
        };
    }

    /** The pitch after the turn: a half turn over turns the head from looking down to looking up. */
    public static float pitch(Turn turn, float pitch) {
        return turn == Turn.FLIP ? -pitch : pitch;
    }
}

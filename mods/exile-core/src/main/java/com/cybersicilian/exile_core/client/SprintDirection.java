package com.cybersicilian.exile_core.client;

import net.minecraft.client.player.LocalPlayer;

/** The sprint key can start a run in any direction. Double-tap stays forward only. */
public final class SprintDirection {
    private SprintDirection() {}

    public static boolean onFoot(LocalPlayer p) {
        return !p.isPassenger() && !p.getAbilities().flying && !p.isFallFlying()
                && !p.isSwimming() && !p.isInWater() && !p.isInLava() && !p.isInFluidType()
                && !p.isMovingSlowly();
    }

    public static boolean start(float forward, float left, boolean sprintKey) {
        return sprintKey && forward * forward + left * left >= 0.8f * 0.8f;
    }

    public static boolean moving(float forward, float left) {
        return Math.abs(forward) > 1.0E-5f || Math.abs(left) > 1.0E-5f;
    }

    /** Minecraft's positive strafe is left, opposite the sign of yaw. */
    public static float jumpYaw(float yaw, float forward, float left) {
        if (!moving(forward, left) || left == 0 && forward > 0) return yaw;
        return yaw - (float) Math.toDegrees(Math.atan2(left, forward));
    }
}

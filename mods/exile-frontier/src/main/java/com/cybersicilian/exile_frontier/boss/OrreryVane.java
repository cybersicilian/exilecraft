package com.cybersicilian.exile_frontier.boss;

import net.minecraft.util.Mth;

/**
 * Client: the Gale Orrery's weathervane on its spring (#2043; split out of {@link GaleOrreryEntity}, #2164). Its yaw and
 * dip, this tick and last, and how fast each swings: a damped spring toward the synced bearing and dip, so it overshoots
 * and wobbles, swaying in the wind between tells.
 */
final class OrreryVane {
    private float vane = -90.0F;
    private float vaneBefore = -90.0F;
    private float vaneSpin;
    private float dip;
    private float dipBefore;
    private float dipSpin;

    /**
     * One tick of the spring toward {@code bearing} and {@code targetDip}. Between tells it sways in the wind; through a
     * gust's tell ({@code told}) it settles on the bearing; {@code aiming} a lance it locks on, stiff and still.
     */
    void swing(float bearing, float targetDip, boolean aiming, boolean told, int tick, int id) {
        float sway = aiming ? 0.0F : (told ? 0.25F : 1.0F) * (7.0F * Mth.sin(tick * 0.09F + id)
                + 4.0F * Mth.sin(tick * 0.23F + id * 2.0F) + 2.0F * Mth.sin(tick * 0.61F));
        float stiff = aiming ? 0.3F : 0.15F;
        float damp = aiming ? 0.7F : 0.3F;
        vaneSpin += Mth.wrapDegrees(bearing + sway - vane) * stiff - vaneSpin * damp;
        vaneBefore = vane;
        vane += vaneSpin;
        dipSpin += (targetDip - dip) * 0.2F - dipSpin * 0.5F;
        dipBefore = dip;
        dip += dipSpin;
    }

    /** A gust spins it round, and the spring brings it back. */
    void kick(float spin) {
        vaneSpin += spin;
    }

    float yaw(float partialTick) {
        return Mth.rotLerp(partialTick, vaneBefore, vane);
    }

    float dip(float partialTick) {
        return Mth.lerp(partialTick, dipBefore, dip);
    }
}

package com.cybersicilian.exile.rules.belt;

/**
 * The drive pulley's rules (#2383, docs/plans/belt-power.md § Mk1): a belt run from a wire, its speed set by a signal.
 * The second axis beside the {@link BeltBody}: the drive sets where the power comes from and how fast the belt goes,
 * up to the body's cap and never past it. Pure: the game side ({@code compat/belt/BeltDrives} in Exile Core) reads the
 * signal and the wire and asks here.
 *
 * <ul>
 *   <li><b>Speed:</b> a signal 0-15 sets the belt from stopped (items held) to its body's cap. A pulley with no signal
 *       source beside it runs at the cap, so a fitted pulley on a bare wire just runs (agents' default).</li>
 *   <li><b>Draw:</b> what the electric motor would draw for that RPM without its 15% loss (power-tiers B2), only while
 *       it runs: the motor takes {@value #MOTOR_FE_AT_MAX_RPM} FE/t at {@value #MOTOR_MAX_RPM} RPM
 *       ({@code createaddition-common.toml fe_at_max_rpm}), so the pulley takes 81.6 FE/t (163 kW) at 256 RPM and
 *       20.4 FE/t at a kelp belt's 64.</li>
 * </ul>
 */
public final class BeltDrive {
    /** The strongest signal: full speed. */
    public static final int SIGNAL_MAX = 15;
    /** The electric motor's draw at its top speed, FE/t (Create Crafts and Additions, our config). */
    public static final double MOTOR_FE_AT_MAX_RPM = 96;
    public static final int MOTOR_MAX_RPM = 256;
    /** What the motor turns into rotation; the pulley skips the loss (B2). */
    public static final double MOTOR_EFFICIENCY = 0.85;
    /** The pulley's buffer, FE: a couple of ticks at full draw, so a wire's per-tick push keeps it running. */
    public static final int BUFFER_FE = 200;
    /** How often, in ticks, the pulley reads its signal. */
    public static final int LOOK_EVERY = 4;

    private BeltDrive() {}

    /**
     * The belt's speed, RPM (unsigned): the body's cap when {@code controlled} is false, else the cap scaled by the
     * signal, rounded.
     */
    public static int rpm(BeltBody body, boolean controlled, int signal) {
        if (!controlled) return body.capRpm();
        int s = Math.max(0, Math.min(SIGNAL_MAX, signal));
        return Math.round(body.capRpm() * s / (float) SIGNAL_MAX);
    }

    /** The draw at {@code rpm}, FE/t: the motor's for that speed, less its loss. Zero when stopped. */
    public static double drawPerTick(int rpm) {
        return MOTOR_FE_AT_MAX_RPM * MOTOR_EFFICIENCY * Math.abs(rpm) / MOTOR_MAX_RPM;
    }

    /**
     * The whole FE to take on game tick {@code tick} at {@code rpm}: over any run of ticks these add up to the exact
     * fractional draw, with no carry to save.
     */
    public static int drawAt(int rpm, long tick) {
        double d = drawPerTick(rpm);
        return (int) (Math.floor(d * (tick + 1)) - Math.floor(d * tick));
    }

    /**
     * The factory engine's setpoint for a belt run at {@code rpm} (#2680): the engine's {@code Drive::Wire} runs a belt at
     * {@code 256 x setpoint / 15} RPM, held to the body's cap ({@code factory_belt.rs}), so the setpoint is the share of
     * 256 RPM, rounded, and at least 1 for a belt that moves at all.
     */
    public static int setpoint(int rpm) {
        if (rpm <= 0) return 0;
        return Math.max(1, Math.min(SIGNAL_MAX, Math.round(SIGNAL_MAX * rpm / (float) MOTOR_MAX_RPM)));
    }

    /** The draw at full speed (256 RPM), FE/t: what the engine's {@code Drive::Wire} scales by its setpoint. */
    public static double fullDraw() {
        return drawPerTick(MOTOR_MAX_RPM);
    }

    /** How much of {@code offered} FE the buffer takes when it holds {@code stored}. */
    public static int accept(int stored, int offered) {
        return Math.max(0, Math.min(offered, BUFFER_FE - stored));
    }
}

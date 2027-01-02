package com.cybersicilian.exile.rules.units;

/** Bounded conversions for a load on an existing shaft. Neither converter stores energy.
 * Charge a whole input quantum, including the clipped end of the last revolution. */
public final class DriveConversion {
    private DriveConversion() {}

    public static final int MOTOR_FE = 1;
    public static final int MOTOR_RPM = Math.toIntExact(Math.min(RotaryDrive.DIRECT.maximum,
            MOTOR_FE * EnergyUnits.WATTS_PER_FE_PER_TICK * 4 / (5 * RotaryDrive.DIRECT.load * EnergyUnits.WATTS_PER_SU)));
    public static final int BEAM_LIMIT = LaserPower.LASER_FE_PER_TICK;

    /** One accepted optical packet can deliver at most three quarters of its energy. */
    public static int delivered(long incident) {
        return Math.toIntExact(LaserPower.received(Math.clamp(incident, 0L, (long) BEAM_LIMIT)));
    }

    /** The useful part really entered the receiver. Never claim an unaccepted remainder. */
    public static int incident(int delivered) {
        if (delivered < 0 || delivered > delivered(BEAM_LIMIT)) throw new IllegalArgumentException("beam conversion");
        return Math.ceilDiv(delivered * 100, LaserPower.RECEIVER_PERCENT);
    }

    public static int remaining(int paid) {
        return RotaryDrive.REVOLUTION - Math.clamp(paid, 0, RotaryDrive.REVOLUTION);
    }

    public static int turn(int paid, int rpm) {
        return Math.min(remaining(paid), RotaryDrive.DIRECT.rpm(rpm));
    }
}

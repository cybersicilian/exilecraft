package com.cybersicilian.exile.rules.units;

import com.cybersicilian.exile.rules.belt.BeltDrive;

/** A receiver is charged for its entire demanded torque. Speed is read again after
 * every connected load has been declared. Under-speed, overload and overspeed fail closed. */
public enum RotaryDrive {
    DIRECT(1,128,2),
    ALTERNATOR(16,BeltDrive.MOTOR_MAX_RPM,16384/BeltDrive.MOTOR_MAX_RPM);

    public static final int REVOLUTION=20*60; // integral RPM-ticks in one shaft revolution
    public static final int FULL_OUTPUT=(int)(BeltDrive.MOTOR_FE_AT_MAX_RPM*.75);
    public final int minimum,maximum,load;

    RotaryDrive(int minimum,int maximum,int load) {
        this.minimum=minimum;
        this.maximum=maximum;
        this.load=load;
    }

    public int rpm(float speed) {
        float magnitude=Math.abs(speed);
        return magnitude>=minimum && magnitude<=maximum?(int)magnitude:0;
    }

    public int inputWatts(int rpm) {
        return Math.toIntExact(load*rpm((float)rpm)*EnergyUnits.WATTS_PER_SU);
    }

    /** Rounds down at the same boundary as the pack alternator. Never promote a direct drive to FE. */
    public int output(int rpm) {
        return this==ALTERNATOR ? rpm((float)rpm)*FULL_OUTPUT/maximum : 0;
    }
}

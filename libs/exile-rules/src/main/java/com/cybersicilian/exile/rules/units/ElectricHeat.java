package com.cybersicilian.exile.rules.units;

/**
 * The Electric Heater (docs/progression/design-calls-power-tiers.md call 1, #1343): heat for a Create basin or fan
 * from FE instead of fuel. It draws a burner's power ({@link EnergyUnits#BURNER_WATTS}, 25 FE/t) only while something
 * uses its heat, and that gives Heated. Wire power alone never reaches Superheated: a laser beam does (call 2, #1344).
 * With the heater in {@code #oritech:laser_powered}, a beam of at least {@link #BEAM_FE_PER_TICK} (200 kW, inside one
 * 256 kW Enderic Laser) fills its beam charge, and while the charge covers a tick's beam draw it is Superheated; that
 * ends blaze-cake logistics for players with lasers (cakes stay the Act 4 road). The heater never heats a steam
 * boiler at any heat: 50 kW in would raise a boiler level worth about 164 kW of rotation, free power before Act 7
 * (rule 5). Beside {@link LaserPower}, the third grid's rates. Balance numbers to tune in play.
 */
public final class ElectricHeat {
    private ElectricHeat() {}

    /** What the heater gives the block above it or the fan's air through it. */
    public enum Heat { COLD, HEATED, SUPERHEATED }

    /** FE a tick the heater draws while its heat is used: a burning furnace's 50 kW. */
    public static final int WIRE_FE_PER_TICK = (int) (EnergyUnits.BURNER_WATTS / EnergyUnits.WATTS_PER_FE_PER_TICK);
    /** Ticks of draw its buffer holds, so a wire that shares its turns among machines doesn't flicker it. */
    public static final int BUFFER_TICKS = 20;
    /** FE the heater's buffer holds. */
    public static final int BUFFER_FE = WIRE_FE_PER_TICK * BUFFER_TICKS;
    /** Ticks between looks for a basin above or a fan's air through it. */
    public static final int LOOK_EVERY = 20;
    /** FE a tick a beam must bring for Superheated, and what the heater draws from its beam charge while it is. */
    public static final int BEAM_FE_PER_TICK = 100;
    /** FE the beam charge holds: as many ticks as the wire buffer, so Superheated ends within a second of the beam. */
    public static final long BEAM_CHARGE_FE = (long) BEAM_FE_PER_TICK * BUFFER_TICKS;
    /** How far a fan may stand from the heater along its axis: Create's own fan range (its {@code fanPushDistance}). */
    public static final int FAN_REACH = 20;

    /** FE the buffer takes of {@code offered}, given what it holds. */
    public static int accept(int stored, int offered) {
        return Math.max(0, Math.min(offered, BUFFER_FE - Math.max(0, stored)));
    }

    /**
     * The heat this tick, while something uses it: Superheated when the beam charge covers a tick's beam draw, else
     * Heated when the wire buffer covers a tick's draw, else cold. Unused, it is cold whatever it holds.
     */
    public static Heat heat(boolean used, int stored, long beam) {
        if (!used) return Heat.COLD;
        if (beam >= BEAM_FE_PER_TICK) return Heat.SUPERHEATED;
        return stored >= WIRE_FE_PER_TICK ? Heat.HEATED : Heat.COLD;
    }

    /** Wire FE a tick's heat costs: the draw while Heated, nothing otherwise (an idle heater draws nothing). */
    public static int draw(Heat heat) {
        return heat == Heat.HEATED ? WIRE_FE_PER_TICK : 0;
    }

    /** Beam FE a tick's heat costs: the beam draw while Superheated (the wire then rests), nothing otherwise. */
    public static int beamDraw(Heat heat) {
        return heat == Heat.SUPERHEATED ? BEAM_FE_PER_TICK : 0;
    }
}

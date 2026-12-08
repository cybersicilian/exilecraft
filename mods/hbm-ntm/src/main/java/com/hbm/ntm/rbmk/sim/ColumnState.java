package com.hbm.ntm.rbmk.sim;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

/**
 * One column's live state, as {@link RbmkSim} steps it: the fields upstream spread over {@code TileEntityRBMKBase}
 * (heat), {@code TileEntityRBMKRod} (flux in), {@code TileEntityRBMKControl} (level), {@code TileEntityRBMKOutgasser}
 * (progress) and the boiler. The column block entity holds one and saves it; the sim never touches the world.
 */
public final class ColumnState {
    public final ColumnType type;
    /** Column heat in °C (upstream's {@code heat}, floor 20). */
    public double heat = 20;
    /** The lid over it is in place: an open column under flux leaks into the land. */
    public boolean lidded = true;

    /** The fuel column's rod, or null. */
    @Nullable public Rod rod;
    /** A storage column's rods (up to three). */
    public final List<Rod> stored = new ArrayList<>();

    /** Flux caught this tick (burned next tick), its fast share, and what the rod burned on last tick. */
    public double fluxIn, fastRatio, lastFlux;

    /** Control rods: how far withdrawn (0 in, 1 out), where it is going, where it started (the surge). */
    public double level, target, startLevel;

    /** Outgasser: it holds something it can irradiate; flux gathered toward {@link RbmkSim#OUTGAS_DURATION}; batches done this tick. */
    public boolean canOutgas;
    public double outgasProgress;
    public int outgasDone;

    /** Boiler: the tank above is a boiler with water; the heater level it shows Create (−1 none, 1 to 3); heat drawn last tick. */
    public boolean boilerWet;
    public int boilerLevel = -1;
    public double boiled;

    /** Flux that met this column while its lid was off, this tick (the land's share is written from it). */
    public double leaked;

    public ColumnState(ColumnType type) { this.type = type; }

    /** The control rod's flux multiplier: its level, plus the manual rod's surge while it drives in (upstream {@code getMult}). */
    public double mult(double surgeMod) {
        if (type == ColumnType.CONTROL && target < startLevel && Math.abs(level - target) > 0.01)
            return level + Math.sin(Math.pow(1 - level, 15) * Math.PI) * (startLevel - target) * surgeMod;
        return level;
    }

    /** Sets a control rod's target, remembering where it started (the surge reads it). */
    public void drive(double to) {
        to = Math.max(0, Math.min(1, to));
        if (to == target) return;
        target = to;
        startLevel = level;
    }
}

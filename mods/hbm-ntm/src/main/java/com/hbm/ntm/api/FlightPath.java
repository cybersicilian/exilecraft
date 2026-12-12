package com.hbm.ntm.api;

import net.minecraft.world.phys.Vec3;

/**
 * The ground track of a strategic missile (docs/plans/hbm-port.md § 2.3, #2528): where along its flight, at
 * {@code t} from 0 (the pad) to 1 (the target), it is over the ground, and how far that is. The port knows no globe, so
 * its own path is a straight line on the block grid; the pack installs the globe's great circle at load time (Exile
 * Core's latitude and longitude). Altitude is the missile's own arc, added on top.
 */
public interface FlightPath {
    /** The ground point (x, z; y ignored) at {@code t} in [0, 1]. */
    Vec3 at(Vec3 from, Vec3 to, double t);

    /** The ground distance in blocks the track covers. */
    double length(Vec3 from, Vec3 to);

    /** No pack installed: a straight line. */
    FlightPath STRAIGHT = new FlightPath() {
        @Override
        public Vec3 at(Vec3 from, Vec3 to, double t) { return from.lerp(to, t); }

        @Override
        public double length(Vec3 from, Vec3 to) { return Math.hypot(to.x - from.x, to.z - from.z); }
    };

    /** The installed path, or {@link #STRAIGHT}. */
    static FlightPath get() { return Holder.path; }

    /** Installs the pack's path (null puts {@link #STRAIGHT} back). */
    static void install(FlightPath path) { Holder.path = path == null ? STRAIGHT : path; }

    final class Holder {
        private static volatile FlightPath path = STRAIGHT;

        private Holder() {}
    }
}

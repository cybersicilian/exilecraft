package com.cybersicilian.exile.rules.assembly;

import com.cybersicilian.exile.rules.forging.ForgeQuality;

/**
 * Putting a tool together by hand: the parts are laid on the bench, the head hangs over the handle swaying, and
 * mallet strikes seat it, drive it home and lock it. How straight it ends up is the fit, half the tool's grade
 * ({@link ToolGrade}).
 *
 * <ul>
 *   <li><b>Seat</b> (the first strike): the head drops where the sway had it, so the tilt is the sway at that moment,
 *       {@code round(sway * }{@value #SEAT_SWING}{@code )}. Strike when it hangs straight.</li>
 *   <li><b>Drive</b> (one strike per part): each strike sinks it one step and pushes it one step away from the side
 *       it lands on: strike the side it leans to and it straightens, the other side and it leans further; the middle
 *       leaves it. A strike near the end of
 *       the sway ({@code |sway| >= }{@value #WOBBLE_AT}) also knocks it one step the way it was swinging, unless the
 *       smith has steady hands.</li>
 *   <li><b>True</b> (a soft mallet, #2690): between the seat and the first drive, a tap moves the head one step back
 *       toward straight without driving it or marking it; once it is driven, only the hammer moves it.</li>
 *   <li><b>Lock</b>: the last drive locks the joint; the fit grade comes from how far it leans.</li>
 * </ul>
 * Tilt is in steps, positive leaning to the smith's right. Pure Java, tested here; Exile Tinkers' assembly block runs
 * it, and its renderer draws the same sway.
 */
public final class Fitting {
    /** Ticks for one full swing of the head. */
    public static final int SWAY_PERIOD = 30;
    /** Steps of tilt at the far end of the sway when the head is seated. */
    public static final int SEAT_SWING = 3;
    /** How far through the sway a strike starts to wobble. */
    public static final double WOBBLE_AT = 0.85;
    /** Hit offsets (in blocks from the centre, across the smith's view) inside this count as the middle. */
    public static final double MIDDLE_HALF_WIDTH = 0.12;

    /** Where a strike lands, across the smith's view. */
    public enum Side {
        LEFT, MIDDLE, RIGHT;

        /** The side of a hit {@code offset} blocks to the smith's right of the centre. */
        public static Side of(double offset) {
            if (offset > MIDDLE_HALF_WIDTH) {
                return RIGHT;
            }
            return offset < -MIDDLE_HALF_WIDTH ? LEFT : MIDDLE;
        }
    }

    /**
     * A joint in progress: whether the head is seated, its tilt, and how many drives it has had of the
     * {@code drives} it takes.
     */
    public record Joint(boolean seated, int tilt, int driven, int drives) {
        public static Joint fresh(int parts) {
            return new Joint(false, 0, 0, drivesFor(parts));
        }

        /** Each drive finishes one piece. Keep its correction but retry that drive if outside tolerance. */
        public Joint checkDrive(int tolerance) {
            if (driven == 0 || Math.abs(tilt) <= tolerance) return this;
            return new Joint(true, tilt, driven - 1, drives);
        }

        public boolean locked() {
            return seated && driven >= drives;
        }
    }

    private Fitting() {
    }

    /** Drive strikes a tool of this many parts takes: one per part, at least two. */
    public static int drivesFor(int parts) {
        return Math.max(2, parts);
    }

    /** The sway at a game tick, -1 (full left) to 1 (full right); {@code phase} offsets one bench from the next. */
    public static double sway(double tick, int phase) {
        return Math.sin(2.0 * Math.PI * (tick + phase) / SWAY_PERIOD);
    }

    /** One strike on the joint. A locked joint takes no more. */
    public static Joint strike(Joint joint, Side side, double sway, boolean steady) {
        if (joint.locked()) {
            return joint;
        }
        if (!joint.seated()) {
            return new Joint(true, (int) Math.round(sway * SEAT_SWING), 0, joint.drives());
        }
        // A blow pushes the head away from the side it lands on.
        int tilt = joint.tilt() + switch (side) {
            case RIGHT -> -1;
            case LEFT -> 1;
            case MIDDLE -> 0;
        };
        if (!steady && Math.abs(sway) >= WOBBLE_AT) {
            tilt += sway > 0 ? 1 : -1;
        }
        return new Joint(true, tilt, joint.driven() + 1, joint.drives());
    }

    /** Whether a soft mallet can true this joint: seated, not yet driven, and leaning. */
    public static boolean trues(Joint joint) {
        return joint.seated() && joint.driven() == 0 && joint.tilt() != 0;
    }

    /** One soft-mallet tap: the seated head one step back toward straight, nothing driven; unchanged when it can't. */
    public static Joint tap(Joint joint) {
        if (!trues(joint)) {
            return joint;
        }
        return new Joint(true, joint.tilt() - Integer.signum(joint.tilt()), 0, joint.drives());
    }

    /** The fit of a locked joint: straight is a masterwork fit, a grade down per step of lean. */
    public static ForgeQuality grade(int tilt) {
        int lean = Math.abs(tilt);
        int index = ForgeQuality.MASTERWORK.ordinal() - lean;
        return ForgeQuality.values()[Math.max(0, index)];
    }
}

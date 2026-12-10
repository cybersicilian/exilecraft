package com.cybersicilian.exile.rules.defence;

import java.util.List;

/**
 * How each raider role acts at a town's edge, whatever mob carries it (docs/invasions-and-defense.md, "Roles, shared
 * with the bands"; #1906): which stretch of its wave's side it marches at, what a sapper digs next, which shots a shield
 * bearer turns, and where an archer stands. No Minecraft types: Legends' {@code raids/roles} goals ask these.
 */
public final class Assault {
    /** Bearings read across the side a wave comes from: its middle and two either way. */
    public static final int FAN = 5;
    /** The fan spans an eighth of a turn: its outer bearings lie this far either side of the middle. */
    public static final double SPREAD = Math.PI / 8;
    /** A raider aims this many blocks outside the barrier on its bearing, then marches on the target. */
    public static final int STAND_OFF = 2;
    /** Sappers dig through blocks softer than stone bricks (6.0); water and lava stop them. */
    public static final float SAP_RESISTANCE = 6.0F;
    /** The deepest a sapper digs below where it began: a footing of {@link Front#DEEP} under the wall stops it. */
    public static final int MAX_DEPTH = Front.DEEP + 1;
    /** A shield bearer turns shots that come at it within this angle (radians) either side of where it faces. */
    public static final double SHIELD_ARC = Math.toRadians(60);
    /** Archers of any kind keep between these distances from what they shoot at. */
    public static final double NEAR = 6, FAR = 14;
    /** A bombard sets up between these distances from the wall it shells (#1913): beyond an arrow turret's reach. */
    public static final double BOMBARD_NEAR = 40, BOMBARD_FAR = 64;
    /** A bombard's shell is in the air this many ticks, and bursts as it lands. */
    public static final int SHELL_FLIGHT = 40;
    /** Gravity and drag on a lobbed shell each tick, as on Minecraft's primed TNT. */
    static final double SHELL_GRAVITY = 0.04, SHELL_DRAG = 0.98;
    /** Pulls closer than this are equal. */
    static final double EVEN = 1e-9;

    private Assault() {
    }

    /** The angle (radians) of the fan's bearing {@code i} (0 to {@link #FAN} - 1) across the side at {@code side}. */
    public static double bearing(double side, int i) {
        return side + (i - FAN / 2) * (2 * SPREAD / (FAN - 1));
    }

    /**
     * The stretch of a side's fan {@code role} marches at: the one it pulls hardest toward ({@link WeakPoints#pull}),
     * equals going to the one nearer the middle, an even fan to the middle itself; -1 for an unread fan.
     */
    public static int aim(RaidRole role, List<Front> fan) {
        if (fan.isEmpty()) return -1;
        int mid = fan.size() / 2, best = mid;
        double most = WeakPoints.pull(role, fan.get(mid));
        for (int d = 1; d < fan.size(); d++) {
            for (int i : new int[]{mid - d, mid + d}) {
                if (i < 0 || i >= fan.size()) continue;
                double p = WeakPoints.pull(role, fan.get(i));
                if (p > most + EVEN) {
                    best = i;
                    most = p;
                }
            }
        }
        return best;
    }

    /**
     * How far out on its bearing a raider aims: {@link #STAND_OFF} outside the barrier standing in column
     * {@code barrier}, or {@code inner} (the town's middle) when the bearing is open ({@code barrier < 0}).
     */
    public static int aimAt(int barrier, int inner) {
        return barrier < 0 ? inner : barrier + STAND_OFF;
    }

    /** Whether a sapper digs a block: not a fluid, not unbreakable, softer than stone bricks. */
    public static boolean saps(float hardness, float resistance, boolean fluid) {
        return !fluid && hardness >= 0 && resistance < SAP_RESISTANCE;
    }

    /** Ticks a sapper takes over one block: half a second, and a second more per point of hardness, five at most. */
    public static int digTicks(float hardness) {
        return (int) Math.min(100, 10 + Math.max(0, hardness) * 20);
    }

    /** A sapper's next move: walk on, dig the block in front at its feet or head, dig down where it stands, or give up. */
    public enum Dig { WALK, FEET, HEAD, DOWN, STUCK }

    /**
     * What a sapper facing its heading meets. "Front" is the next column toward the heading: at its feet, at its head
     * and over its head. Open is nothing a walker bumps; soft is what a sapper digs ({@link #saps}).
     *
     * @param ownOverOpen nothing over its own head (it is not under the wall)
     * @param depth       how far below where it began it has dug down
     */
    public record Ahead(boolean feetOpen, boolean feetSoft, boolean headOpen, boolean headSoft, boolean overOpen,
                        boolean ownOverOpen, int depth) {
    }

    /**
     * The sapper's tunnel (docs: it digs under the wall through blocks softer than stone bricks): straight through what
     * is soft; down beside a hard wall, to {@link #MAX_DEPTH} at most; along under it; and up again past it, leaving a
     * step to climb out on. A clear way or a step it can take is walked.
     */
    public static Dig sap(Ahead a) {
        if (a.headOpen() && (a.feetOpen() || (a.overOpen() && a.ownOverOpen()))) return Dig.WALK;
        if (!a.headOpen() && a.headSoft() && a.overOpen() && a.ownOverOpen()) return Dig.HEAD;
        if ((a.feetOpen() || a.feetSoft()) && (a.headOpen() || a.headSoft())) return a.feetOpen() ? Dig.HEAD : Dig.FEET;
        return a.depth() < MAX_DEPTH ? Dig.DOWN : Dig.STUCK;
    }

    /**
     * Whether a shot from ({@code dx}, {@code dz}) off a shield bearer facing {@code yaw} (degrees, Minecraft's: 0 south,
     * 90 west) meets the shield: it comes from in front, within {@link #SHIELD_ARC}. From the side or behind it hits.
     */
    public static boolean shields(float yaw, double dx, double dz) {
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len == 0) return false;
        double r = Math.toRadians(yaw);
        return (-Math.sin(r) * dx + Math.cos(r) * dz) / len >= Math.cos(SHIELD_ARC);
    }

    /** An archer {@code distance} from its mark: -1 backs off, +1 closes in, 0 holds and shoots. */
    public static int keep(double distance) {
        return keep(distance, NEAR, FAR);
    }

    /** A shooter {@code distance} from its mark that keeps {@code near} to {@code far} off: -1 backs off, +1 closes in, 0 holds. */
    public static int keep(double distance, double near, double far) {
        return distance < near ? -1 : distance > far ? 1 : 0;
    }

    /**
     * The starting velocity (blocks a tick) that lobs a shell {@code dx}, {@code dy}, {@code dz} off in {@code ticks}
     * ticks, under {@link #SHELL_GRAVITY} and {@link #SHELL_DRAG} (gravity, then the move, then the drag, each tick).
     */
    public static double[] lob(double dx, double dy, double dz, int ticks) {
        double carry = 0, fall = 0, keep = 1, sunk = 0;
        for (int k = 0; k < ticks; k++) {
            sunk = sunk * SHELL_DRAG + SHELL_GRAVITY; // the speed gravity has taken off by this tick's move
            carry += keep;
            fall += sunk;
            keep *= SHELL_DRAG;
        }
        return new double[]{dx / carry, (dy + fall) / carry, dz / carry};
    }
}

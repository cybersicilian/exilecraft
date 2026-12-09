package com.cybersicilian.exile_legends.raids.invasion;

import java.util.Map;
import java.util.Optional;

/**
 * Outriders' rules (#2185; docs/progression/terraria/enemies.md thin spot 9): before an invasion is heralded, its
 * force sends a scout down a town's road. It rides in, looks the town over and rides home to its camp. Three ends:
 * <ul>
 *   <li>{@link Outcome#REPORTED}: it got home unharmed. The force's next herald against that town is likelier
 *       ({@link #odds}) and comes from the camp's side.</li>
 *   <li>{@link Outcome#TAILED}: it got home with a player riding behind it most of the way back. It still reports, but
 *       the camp goes on the player's atlas, so the side the force will come from is known.</li>
 *   <li>{@link Outcome#SLAIN}: killed. The force can't be heralded against that town for {@link #SLAIN_DELAY_DAYS}
 *       days, and one earlier report is lost with it.</li>
 * </ul>
 * No Minecraft types, so the numbers are tested on their own ({@code OutridersTest}).
 */
public final class Outriders {
    /** Invasion id to the entity its outrider is. Another force gets outriders by a row here. */
    public static final Map<String, String> RIDERS = Map.of("exile_legends:hollowed_muster", "minecraft:pillager");

    /** How far down its road from the town's centre an outrider appears. */
    public static final int ROAD_OUT = 64;
    /** How far from the town's centre its camp lies, on the same bearing as where it appeared. */
    public static final int CAMP_OUT = 192;
    /** It has seen the town once it gets this close to the centre, and turns for home. */
    public static final int SEEN_AT = 16;
    /** It is home within this many blocks of its camp. */
    public static final int HOME_AT = 8;
    /** A player this close to it on its way home counts as following it. */
    public static final int TAIL_RANGE = 48;
    /** The share of its way home a player must have followed it for the camp to be marked. */
    public static final double TAIL_SHARE = 0.6;
    /** The chance a watched town gets an outrider on a day it can. */
    public static final double DAILY_CHANCE = 0.5;
    /** Days a slain outrider holds its force's herald back from that town. */
    public static final int SLAIN_DELAY_DAYS = 3;
    /** Each report adds this share of the base chance to the herald's roll, for at most {@link #MAX_REPORTS} reports. */
    public static final double PER_REPORT = 0.5;
    public static final int MAX_REPORTS = 3;

    public enum Outcome {
        REPORTED, TAILED, SLAIN
    }

    private Outriders() {
    }

    /** The entity an invasion's outrider is, if the invasion sends them. */
    public static Optional<String> rider(String invasion) {
        return Optional.ofNullable(RIDERS.get(invasion));
    }

    /** The herald's chance against a town its force has had {@code reports} outriders come back from: 1x to 2.5x, at most 1. */
    public static double odds(double chance, int reports) {
        int r = Math.max(0, Math.min(MAX_REPORTS, reports));
        return Math.min(1.0, chance * (1 + PER_REPORT * r));
    }

    /** Whether a ride home was followed closely enough to find the camp: {@code watched} of {@code checks} looks. */
    public static boolean tailed(int watched, int checks) {
        return checks > 0 && watched >= TAIL_SHARE * checks;
    }

    /** The reports a town has after an outrider's end. */
    public static int reportsAfter(int reports, Outcome outcome) {
        return switch (outcome) {
            case REPORTED, TAILED -> Math.min(MAX_REPORTS, reports + 1);
            case SLAIN -> Math.max(0, reports - 1);
        };
    }

    /** The day a town's herald is held back to after an outrider's end ({@code held}: the hold it had before). */
    public static long heldAfter(long held, long day, Outcome outcome) {
        return outcome == Outcome.SLAIN ? Math.max(held, day + SLAIN_DELAY_DAYS) : held;
    }
}

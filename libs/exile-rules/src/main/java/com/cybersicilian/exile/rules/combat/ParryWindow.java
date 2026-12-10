package com.cybersicilian.exile.rules.combat;

/**
 * The parry window (#731; {@code docs/bosses/aether-side-bosses.md} § The parry rule): a guard raised just before a
 * blow lands turns it. It knows no boss: any duelist whose blow lands at a known tick asks it (the Valkyrie Queen's
 * lunge and Tilt first, the Meridian Keeper's Dissonant wraiths later).
 *
 * <ul>
 *   <li><b>Parry</b>: a guard up and facing the blow, raised no more than {@link #WINDOW} ticks before the impact
 *       (the impact tick itself counts). No damage; the attacker is thrown off balance.</li>
 *   <li><b>Block</b>: a guard up and facing it, held longer. The blow drives through for its blocked share.</li>
 *   <li><b>Hit</b>: no guard, or the guard faces away. Full damage.</li>
 * </ul>
 * The attacker's tell flashes {@link #FLASH_LEAD} ticks before the impact, inside the window, so raising the guard on
 * the flash always parries; a ping of 100 ms (2 ticks) still leaves 6 ticks of it. Timing is read on the server
 * against the tick the guard went up.
 */
public final class ParryWindow {
    /** What a guard made of a blow. */
    public enum Outcome { PARRY, BLOCK, HIT }

    /** Ticks before the impact a raised guard still parries. */
    public static final int WINDOW = 10;
    /** Ticks before the impact the attacker's tell flashes. */
    public static final int FLASH_LEAD = 8;
    /** A guard with no recorded raise: up since before anyone watched, so held long. */
    public static final long NEVER = Long.MIN_VALUE;

    private ParryWindow() {}

    /** The outcome with the standard window. */
    public static Outcome judge(long raisedAt, long impact, boolean guarding, boolean facing) {
        return judge(raisedAt, impact, guarding, facing, WINDOW);
    }

    /**
     * What a blow landing at {@code impact} meets: a guard raised at {@code raisedAt} ({@link #NEVER} when unknown),
     * up now ({@code guarding}) and turned toward the blow ({@code facing}).
     */
    public static Outcome judge(long raisedAt, long impact, boolean guarding, boolean facing, int window) {
        if (!guarding || !facing) return Outcome.HIT;
        if (raisedAt == NEVER) return Outcome.BLOCK;
        return Math.max(0, impact - raisedAt) <= window ? Outcome.PARRY : Outcome.BLOCK;
    }

    /** Damage the outcome lets through, given a hit's and a block's figures. */
    public static double damage(Outcome outcome, double hit, double blocked) {
        return switch (outcome) {
            case PARRY -> 0;
            case BLOCK -> blocked;
            case HIT -> hit;
        };
    }

    /** Whether the guard went up before the flash (held through the whole tell): Hollow's feint counts these. */
    public static boolean early(long raisedAt, long impact) {
        return raisedAt != NEVER && impact - raisedAt > FLASH_LEAD;
    }

    /**
     * Whether a guard looking along {@code (viewX, viewZ)} faces a blow coming from {@code (toX, toZ)} (both on the
     * ground plane, from the guard): within a quarter turn either side, as a vanilla shield.
     */
    public static boolean faces(double viewX, double viewZ, double toX, double toZ) {
        return viewX * toX + viewZ * toZ > 0;
    }
}

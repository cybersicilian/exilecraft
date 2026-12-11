package com.cybersicilian.exile.rules.agility;

import com.cybersicilian.exile.rules.body.BodyPenalties;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Agility as a trained skill, RuneScape-style (design bible: Body, movement and implants). The movement mod (a private
 * fork of Parkour Movement, or Simple Parkour) asks these rules instead of its own points and tree: a move is
 * unlocked by Agility level, blocked while a leg is hurt, and paced by a stamina bar that the Stamina attribute
 * raises and armour makes costlier.
 */
public final class AgilityRules {
    private AgilityRules() {}

    /** The moves the bible names, in unlock order; FENCE_HOP is Jump Over Fences' hop (#670). */
    public enum Move {
        ROLL, LEDGE_CLIMB, FENCE_HOP, WALL_RUN, SLIDE, WALL_JUMP_CHAIN, AIR_DASH, ROPE_SWING, ROLL_CANCELS_FALL;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Optional<Move> byId(String id) {
            try {
                return Optional.of(valueOf(id.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                return Optional.empty();
            }
        }
    }

    /** Whether a move can be done now, and if not, why. */
    public enum Verdict { ALLOWED, LOCKED, INJURED }

    public static int unlockLevel(Move move, AgilityConfig cfg) {
        return switch (move) {
            case ROLL -> cfg.rollLevel();
            case LEDGE_CLIMB -> cfg.ledgeClimbLevel();
            case FENCE_HOP -> cfg.fenceHopLevel();
            case WALL_RUN -> cfg.wallRunLevel();
            case SLIDE -> cfg.slideLevel();
            case WALL_JUMP_CHAIN -> cfg.wallJumpChainLevel();
            case AIR_DASH -> cfg.airDashLevel();
            case ROPE_SWING -> cfg.ropeSwingLevel();
            case ROLL_CANCELS_FALL -> cfg.rollCancelsFallLevel();
        };
    }

    /** A hurt leg stops every move (the body's parkour limit); otherwise the Agility level decides. */
    public static Verdict allowed(Move move, int agilityLevel, BodyPenalties body, AgilityConfig cfg) {
        if (agilityLevel < unlockLevel(move, cfg)) return Verdict.LOCKED;
        if (!body.parkour()) return Verdict.INJURED;
        return Verdict.ALLOWED;
    }

    /**
     * The bar's size: base plus {@code bonus} (what Stamina Vessels and gear give, Exile Core's {@code Vitals}), shrunk
     * by a hurt torso and stamina-draining sickness.
     */
    public static double maxStamina(int bonus, BodyPenalties body, AgilityConfig cfg) {
        double raw = cfg.baseStamina() + bonus * cfg.staminaPerPoint();
        return raw * Math.max(0, body.stamina());
    }

    /**
     * What a move costs: the movement mod's base cost, more in armour, less with Agility's flat bonus ({@code levelDiscount} is {@code FlatBonus.at(agility.stamina_cost, level)}, 0.3 at 99).
     */
    public static double staminaCost(double base, int armorPoints, double levelDiscount, AgilityConfig cfg) {
        double cost = base * (1 + Math.max(0, armorPoints) * cfg.armorCostPerPoint());
        return cost * (1 - Math.min(1, Math.max(0, levelDiscount)));
    }

    /**
     * The Agility level that unlocks each ParCool action, by its id path (#933; docs/progression/families/gear.md hook
     * 10): ParCool's own skill tree and points are off, Agility is the tree. Actions not listed open at
     * {@link #PARCOOL_DEFAULT_LEVEL}.
     */
    public static final Map<String, Integer> PARCOOL_LEVELS = Map.ofEntries(
            Map.entry("breakfall", 1), Map.entry("hang_on", 1), Map.entry("climb_up", 1),
            Map.entry("crawl", 1), Map.entry("wall_run", 20), Map.entry("horizontal_wall_run", 20), Map.entry("slide", 30),
            Map.entry("fast_run", 45), Map.entry("long_jump", 45), Map.entry("grapple", 60),
            Map.entry("ride_zipline", 60));
    public static final int PARCOOL_DEFAULT_LEVEL = 10;
    /**
     * ParCool actions a perk node opens instead of a level (#98), in the order {@code AgilitySync} sends them: Vault
     * (Runner, 15) hops low walls mid-sprint; Kick Off (Runner, 50) kicks off a wall to change direction in the air;
     * Sprinting's Slide (65) opens the slide early: an action listed in both maps opens by the perk or by its level,
     * whichever comes first (#1837); one only here needs the perk.
     */
    public static final java.util.List<Map.Entry<String, String>> PARCOOL_PERKS = java.util.List.of(
            Map.entry("vault", "agility.vault"), Map.entry("wall_jump", "agility.kick_off"),
            Map.entry("slide", "sprinting.slide"));

    /** The perk node that opens a ParCool action, or null when only its level does. */
    public static String parcoolPerk(String path) {
        for (Map.Entry<String, String> e : PARCOOL_PERKS) if (e.getKey().equals(path)) return e.getValue();
        return null;
    }
    /**
     * ParCool actions that never start, for anyone: the pack has one dodge, Monster Expansion's roll (Ian, 2026-12-01;
     * #1474), so ParCool's dodge is off.
     */
    public static final java.util.Set<String> PARCOOL_OFF = java.util.Set.of("dodge");

    /** Whether a perk-opened ParCool action also opens by Agility level ({@link #PARCOOL_LEVELS} lists it). */
    public static boolean parcoolLevelToo(String path) { return PARCOOL_LEVELS.containsKey(path); }

    /** Whether a ParCool action ({@code path} of its id) is off for everyone. */
    public static boolean parcoolOff(String path) { return PARCOOL_OFF.contains(path); }

    /** The Agility level a ParCool action ({@code path} of its id, e.g. {@code wall_run}) needs. */
    public static int parcoolLevel(String path) { return PARCOOL_LEVELS.getOrDefault(path, PARCOOL_DEFAULT_LEVEL); }

    /** A grappling line's reach at Agility 1 and 99, as shares of the hook's own (#824); linear between. */
    public static final double GRAPPLE_REACH_MIN = 0.5, GRAPPLE_REACH_MAX = 1.5;

    /** How far a thrown grappling hook holds: half the hook's own reach at Agility 1, half again more at 99. */
    public static double grappleReach(double base, int agilityLevel) {
        double t = (Math.min(99, Math.max(1, agilityLevel)) - 1) / 98.0;
        return base * (GRAPPLE_REACH_MIN + (GRAPPLE_REACH_MAX - GRAPPLE_REACH_MIN) * t);
    }
}

package com.cybersicilian.exile.rules.agility;

import com.cybersicilian.exile.rules.body.BodyPenalties;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** The body determines which movements are safe. Practice saves stamina and improves a throw. */
public final class AgilityRules {
    private AgilityRules() {}

    /** Stable order for the client movement mask. */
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
    public enum Verdict { ALLOWED, INJURED }

    public static Verdict allowed(BodyPenalties body) {
        return body.parkour() ? Verdict.ALLOWED : Verdict.INJURED;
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
     * What a move costs: the movement mod's base cost, more in armour, less with Agility's flat bonus ({@code levelDiscount} is {@code FlatBonus.at(agility.stamina_cost, level)}, 0.4 at 99).
     */
    public static double staminaCost(double base, int armorPoints, double levelDiscount, AgilityConfig cfg) {
        double cost = base * (1 + Math.max(0, armorPoints) * cfg.armorCostPerPoint());
        return cost * (1 - Math.min(1, Math.max(0, levelDiscount)));
    }

    /** Keep one roll provider. A separate injury check applies to both sides of a start packet. */
    public static boolean parcoolOff(String path) { return "dodge".equals(path); }

    /** On successful execution these techniques return a little stamina. */
    public static final Map<String, String> FOOTWORK = Map.of(
            "vault", "agility.vault", "wall_jump", "agility.kick_off", "slide", "sprinting.slide");

    /** A grappling line's reach at Agility 1 and 99, as shares of the hook's own (#824); linear between. */
    public static final double GRAPPLE_REACH_MIN = 0.5, GRAPPLE_REACH_MAX = 1.5;

    /** How far a thrown grappling hook holds: half the hook's own reach at Agility 1, half again more at 99. */
    public static double grappleReach(double base, int agilityLevel) {
        double t = (Math.min(99, Math.max(1, agilityLevel)) - 1) / 98.0;
        return base * (GRAPPLE_REACH_MIN + (GRAPPLE_REACH_MAX - GRAPPLE_REACH_MIN) * t);
    }
}

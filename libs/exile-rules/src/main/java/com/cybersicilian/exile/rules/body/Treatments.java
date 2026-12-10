package com.cybersicilian.exile.rules.body;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * Treating wounds (Design tab: The body, the "Treated by" column). Treating trains nothing (Skills and perks tab:
 * Medicine); making the treatment trains its own skill.
 * <ul>
 *   <li>Head: bandages, flasks, rest.</li>
 *   <li>Torso: bandages, flasks, a bed in a good home.</li>
 *   <li>Arms: splints, bandages, flasks.</li>
 *   <li>Legs: splints, flasks, then rest (a broken leg must be splinted before rest heals it).</li>
 * </ul>
 */
public final class Treatments {
    private Treatments() {}

    public enum Treatment { BANDAGE, SPLINT, FLASK, REST, BED }

    /** Whether the table lets {@code t} treat this kind of part at all. */
    public static boolean allowed(Treatment t, BodyPart p) {
        return switch (p.kind) {
            case HEAD -> t == Treatment.BANDAGE || t == Treatment.FLASK || t == Treatment.REST;
            case TORSO -> t == Treatment.BANDAGE || t == Treatment.FLASK || t == Treatment.BED;
            case ARM -> t == Treatment.SPLINT || t == Treatment.BANDAGE || t == Treatment.FLASK;
            case LEG -> t == Treatment.SPLINT || t == Treatment.REST || t == Treatment.FLASK;
        };
    }

    /** Whether {@code t} would do anything for this part right now. */
    public static boolean canTreat(Treatment t, BodyPart p, BodyHealth body, Wounds wounds) {
        if (!allowed(t, p) || body.fraction(p) >= 1) return false;
        return switch (t) {
            case BANDAGE -> !wounds.bandaged(p);
            case SPLINT -> !wounds.splinted(p);
            case REST -> !(p.isLeg() && body.broken(p) && !wounds.splinted(p));
            default -> true;
        };
    }

    /**
     * The part a held bandage or splint goes to when used on yourself: the most hurt part it can treat, broken limbs
     * first for a splint. Empty if nothing needs it.
     */
    public static Optional<BodyPart> target(Treatment t, BodyHealth body, Wounds wounds) {
        BodyPart best = null;
        double bestScore = -1;
        for (BodyPart p : BodyPart.values()) {
            if (!canTreat(t, p, body, wounds)) continue;
            double score = body.injury(p) + (t == Treatment.SPLINT && body.broken(p) ? 1 : 0);
            if (score > bestScore) {
                best = p;
                bestScore = score;
            }
        }
        return Optional.ofNullable(best);
    }

    /**
     * Applies a bandage, splint or flask to a part; returns the health healed (0 if it could not be used).
     * {@code flaskHeal} is the flask's own strength, set by its formula (Alchemy tab).
     */
    public static double apply(Treatment t, BodyPart p, BodyHealth body, Wounds wounds, double flaskHeal, BodyConfig cfg) {
        if (!canTreat(t, p, body, wounds)) return 0;
        return switch (t) {
            case BANDAGE -> {
                wounds.bandage(p);
                yield body.heal(p, cfg.bandageHeal());
            }
            case SPLINT -> {
                wounds.splint(p);
                yield body.heal(p, cfg.splintHeal());
            }
            case FLASK -> body.heal(p, flaskHeal);
            case REST, BED -> 0; // over time or on waking: see rest() and bed()
        };
    }

    /**
     * Rest: when not hurt for a while, parts that rest can heal regain health slowly, slowed by a hurt torso and by
     * sickness ({@code healing} from {@link BodyPenalties}). Returns what each part healed.
     */
    public static Map<BodyPart, Double> rest(BodyHealth body, Wounds wounds, double seconds, double secondsSinceHurt,
                                             double healing, BodyConfig cfg) {
        Map<BodyPart, Double> healed = new EnumMap<>(BodyPart.class);
        if (secondsSinceHurt < cfg.restDelaySeconds()) return healed;
        double amount = cfg.restHealPerMinute() * seconds / 60.0 * Math.max(0, healing);
        for (BodyPart p : BodyPart.values()) {
            if (!canTreat(Treatment.REST, p, body, wounds)) continue;
            double h = body.heal(p, amount);
            if (h > 0) healed.put(p, h);
        }
        return healed;
    }

    /**
     * Waking from a bed: the torso gets back a share of its missing health, scaled by how good the home is (full at
     * the good-home score, nothing in a home with no score). Returns the health healed.
     */
    public static double bed(BodyHealth body, double homeScore, BodyConfig cfg) {
        if (!allowed(Treatment.BED, BodyPart.TORSO)) return 0;
        double home = Math.max(0, Math.min(1, homeScore / cfg.bedGoodHomeScore()));
        double missing = body.max(BodyPart.TORSO) - body.health(BodyPart.TORSO);
        return body.heal(BodyPart.TORSO, missing * cfg.bedHealShare() * home);
    }

    /** Whether the home is good enough for its bed to cure lung sickness. */
    public static boolean goodHome(double homeScore, BodyConfig cfg) {
        return homeScore >= cfg.bedGoodHomeScore();
    }
}

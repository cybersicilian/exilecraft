package com.cybersicilian.exile.rules;

import java.util.HashMap;
import java.util.Map;

/** Per-character practice. Stored XP and all level thresholds stay in XpCurve units. */
public final class TrainingPace {
    // Damage pays per point, work per item, movement per distance, sleep once a night.
    // Explicit cohorts let tools/skills/check_pace.py flag a new skill for review.
    public static double weight(String id) {
        return switch (id) {
            case "archery", "gunnery", "throwing", "warrior" -> 0.375;
            case "digging" -> 0.5;
            case "agility", "construction", "cooking", "engineering", "farming", "gardening", "jumping",
                    "logging", "masonry", "mining", "observation", "sentinel" -> 1;
            case "alchemy", "arcana", "channeling", "chemistry", "cursed", "dyeing", "exploration", "foraging",
                    "gliding", "helm", "hoarding", "hunting", "husbandry", "improvised_weapons", "logistics",
                    "piloting", "riding", "salvage", "skating", "smithing", "tailoring", "trade",
                    "waste_management" -> 2;
            case "arson", "bravery", "commanding", "curating", "dodging", "enchanting", "falling", "fencing",
                    "firemaking", "gemcutting", "gunsmithing", "history", "hydrology", "improvised_armour",
                    "looting", "musicianship", "navigation", "performance", "plundering", "pottery",
                    "precision", "preserving", "pyrotechnics", "rummaging", "siegecraft", "sneaking",
                    "snowball_fights", "spelunking", "sprinting", "summoning", "swimming", "tidying", "warding"
                    -> 3;
            case "bartering", "bomb_squad", "burglary", "cybernetics", "disguise", "fermentation", "fishing",
                    "forgery", "getting_ambushed", "gossip", "grave_robbing", "intimidation", "last_legs",
                    "lich", "licking", "linguistics", "lockpicking", "lying", "pest_control", "petting",
                    "photography", "pickpocketing", "programming", "reading", "recovery", "resilience",
                    "running_away", "self_awareness", "smuggling", "social", "standing_still", "trapfinding", "vampire",
                    "vandalism", "werewolf" -> 5;
            case "afterglow", "allergies", "antivenom", "bird_feeding", "bribery", "carousing", "clumsiness",
                    "coaching", "corrosion", "deep_breaths", "eating", "emberskin", "fasting", "getting_lost",
                    "grounding", "hats", "hitchhiking", "middle_management", "percussive_maintenance",
                    "rotproof", "shivering", "spellshock", "stargazing", "storm_chasing", "teaching",
                    "under_pressure", "watchkeeping" -> 8;
            case "bounty_hunting", "caravaneering", "doing_time", "freeloading", "gift_giving",
                    "highway_robbery", "hosting", "property", "rustling", "seed_spitting",
                    "tax_evasion", "undertaking" -> 12;
            case "bushcraft", "insomnia", "napping" -> 24;
            case "hugging" -> 60; // once per partner per hour
            default -> 1; // external skills
        };
    }

    private static long width(int level) {
        return XpCurve.xpForLevel(level + 1) - XpCurve.xpForLevel(level);
    }

    // Preserve the opening curve, then add 18 weighted practice points per level.
    // The rarest acts need fewer repetitions later, when even one night is a long wait.
    public static double factor(String id, int level) {
        int step = Math.clamp(level, 1, XpCurve.MAX_LEVEL - 1);
        double weight = weight(id);
        double rarity = weight >= 12 ? 1 + (step - 1) / 20.0 : 1;
        return weight * rarity * Math.max(1, (double) width(step) / (83 + 18 * (step - 1)));
    }

    // Express recent work in level widths so the same curve follows the full XP table.
    // The scale sets where diminishing returns become noticeable, never a maximum.
    // Scarcer activities tend to pay in larger, more widely spaced installments.
    private static double scale(String id) {
        return 0.36 + 0.045 * Math.log1p(weight(id) / 4);
    }

    private static final double DECAY_TICKS = 20.0;
    private final Map<String, Burst> bursts = new HashMap<>();

    private static final class Burst {
        long tick;
        double work;
    }

    // Sixth root of log(1 + x^6): linear for small actions, increasing without bound.
    private static double progress(double x) {
        double cube = x * x * x;
        return Math.pow(Math.log1p(cube * cube), 1.0 / 6);
    }

    /** Pay the marginal value of this action. Splitting a batch within a tick gives
     * the same total at a fixed level. Recent work fades continuously between actions. */
    public double earn(String id, int level, long tick, double xp) {
        if (!(xp > 0)) return 0;
        if (level >= XpCurve.MAX_LEVEL) return xp;
        Burst b = bursts.computeIfAbsent(id, ignored -> new Burst());
        double previous = tick < b.tick ? 0 : b.work * Math.exp((b.tick - tick) / DECAY_TICKS);
        double scale = scale(id) * width(level);
        b.tick = tick;
        b.work = previous + xp / scale;
        return scale * (progress(b.work) - progress(previous));
    }

    /** Apply overflow at its own level, including on the action that first earns mastery. */
    public double award(String id, int level, long total, String overflow, int overflowLevel,
                        long tick, double earned) {
        double raw = earned * factor(id, level == XpCurve.MAX_LEVEL ? overflowLevel : level);
        return apply(id, level, total, overflow, overflowLevel, tick, raw);
    }

    /** Cached XP was already weighted when earned. Only debit the part actually released. */
    public long payback(String id, int level, long total, String overflow, int overflowLevel,
                        long tick, long offered) {
        return Math.round(apply(id, level, total, overflow, overflowLevel, tick, offered));
    }

    private double apply(String id, int level, long total, String overflow, int overflowLevel,
                         long tick, double raw) {
        if (level == XpCurve.MAX_LEVEL || total >= XpCurve.xpForLevel(XpCurve.MAX_LEVEL)) return earn(overflow, overflowLevel, tick, raw);
        double gain = earn(id, level, tick, raw);
        long left = XpCurve.xpForLevel(XpCurve.MAX_LEVEL) - total;
        if (gain <= left || id.equals(overflow)) return gain;
        return left + earn(overflow, overflowLevel, tick, gain - left);
    }
}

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

    // Hard time gates already limit attempts. Even these stay below one full level.
    public static double capacity(String id) {
        return switch (id) {
            case "hugging", "napping", "insomnia", "bushcraft" -> 0.85;
            default -> 0.5;
        };
    }

    // A single swing, shift-craft or chain of callbacks shares half a bar. Refill over five
    // seconds. Count actual payouts including party payback, never debit unspent cache.
    private static final int REFILL_TICKS = 100;
    private final Map<String, Burst> bursts = new HashMap<>();

    private static final class Burst {
        long tick;
        double remaining;

        Burst(double capacity) { remaining = capacity; }
    }

    public long room(String id, int level, long tick) {
        if (level >= XpCurve.MAX_LEVEL) return Long.MAX_VALUE;
        Burst b = bursts.computeIfAbsent(id, ignored -> new Burst(capacity(id)));
        if (tick < b.tick) b.remaining = capacity(id);
        else b.remaining = Math.min(capacity(id), b.remaining + (tick - b.tick) * 0.5 / REFILL_TICKS);
        b.tick = tick;
        return (long) (b.remaining * width(level));
    }

    public void spend(String id, int level, long paid) {
        if (level >= XpCurve.MAX_LEVEL) return;
        Burst b = bursts.get(id);
        b.remaining = Math.max(0, b.remaining - (double) paid / width(level));
    }
}

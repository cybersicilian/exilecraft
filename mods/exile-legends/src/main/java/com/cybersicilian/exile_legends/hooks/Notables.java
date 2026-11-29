package com.cybersicilian.exile_legends.hooks;

import java.util.Locale;
import java.util.Set;

/**
 * What the Chronicle counts as worth writing down, and the small words it writes them with. No Minecraft types.
 */
public final class Notables {
    /**
     * Bosses by entity type id, beside anything in {@code #c:bosses}: Frontier's Tolling Ring and Foundry Keeper,
     * and vanilla's three.
     */
    public static final Set<String> BOSS_IDS = Set.of(
            "exile_frontier:tolling_ring",
            "exile_frontier:foundry_keeper",
            "minecraft:wither",
            "minecraft:ender_dragon",
            "minecraft:warden");

    private static final String[] ORDINALS = {"first", "second", "third", "fourth", "fifth", "sixth", "seventh",
            "eighth", "ninth", "tenth", "eleventh", "twelfth", "thirteenth", "fourteenth", "fifteenth", "sixteenth",
            "seventeenth", "eighteenth", "nineteenth", "twentieth"};

    private Notables() {}

    /** "third" for 3; "21st", "42nd", "113th" past twenty. */
    public static String ordinal(int n) {
        if (n >= 1 && n <= ORDINALS.length) return ORDINALS[n - 1];
        int mod100 = Math.floorMod(n, 100);
        String suffix = mod100 >= 11 && mod100 <= 13 ? "th" : switch (Math.floorMod(n, 10)) {
            case 1 -> "st";
            case 2 -> "nd";
            case 3 -> "rd";
            default -> "th";
        };
        return n + suffix;
    }

    /** "the Plains" for a biome name; a name that already starts with "the" is left alone. */
    public static String withArticle(String name) {
        if (name.isEmpty()) return name;
        return name.toLowerCase(Locale.ROOT).startsWith("the ") ? name : "the " + name;
    }

    /** "in the first autumn" from ChronicleText's "In the first autumn", for the middle of a sentence. */
    public static String lowerFirst(String s) {
        return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }
}

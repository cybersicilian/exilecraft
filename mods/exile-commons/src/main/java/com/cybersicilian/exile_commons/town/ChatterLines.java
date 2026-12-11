package com.cybersicilian.exile_commons.town;

import java.util.List;

/**
 * How many lines each thing a townsperson says in {@code world.TownChatter} has (2026-12-11): why their shop is empty,
 * the town's shortages, and greetings by regard and mood. No Minecraft types; a unit test finds every line.
 */
public final class ChatterLines {
    public static final int BUSINESS_LINES = 3, NEEDS_LINES = 3, GREET_LINES = 3;

    /** {@code exile_commons.topic.<what>.<n>} groups, each {@code lines} long. */
    public record Group(String what, int lines) {}

    /** Every group a line can be picked from. */
    public static List<Group> all() {
        List<Group> out = new java.util.ArrayList<>();
        for (String s : List.of("business.stock.out", "business.coin.short", "business.room.none", "business.wares")) {
            out.add(new Group(s, BUSINESS_LINES));
        }
        for (String s : List.of("town", "also", "mine")) out.add(new Group("needs." + s, NEEDS_LINES));
        out.add(new Group("greet.stranger", GREET_LINES));
        for (String r : List.of("hostile", "wary", "friendly", "trusted", "devoted")) out.add(new Group("greet.regard." + r, GREET_LINES));
        for (String m : List.of("miserable", "unhappy", "happy", "joyful")) out.add(new Group("greet.mood." + m, GREET_LINES));
        return out;
    }

    private ChatterLines() {}
}

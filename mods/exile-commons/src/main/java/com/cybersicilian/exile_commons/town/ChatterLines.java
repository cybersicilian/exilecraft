package com.cybersicilian.exile_commons.town;

import java.util.List;

/**
 * How many lines each of a townsperson's conversation topics has ({@code world.TownChatter}, 2026-12-11), and the
 * shades each is said in. No Minecraft types; a unit test finds every line in the lang file.
 */
public final class ChatterLines {
    public static final int BUSINESS_LINES = 3, SELF_LINES = 3, GOSSIP_LINES = 3, ME_LINES = 3, NEEDS_LINES = 3,
            PLACE_LINES = 3, COMPLIMENT_LINES = 4, GREET_LINES = 3, OPEN_LINES = 4;

    /** {@code exile_commons.topic.<what>.<n>} groups, each {@code lines} long. */
    public record Group(String what, int lines) {}

    public static final List<String> REGARD = List.of("hostile", "wary", "neutral", "friendly", "trusted", "devoted");
    public static final List<String> MOODS = List.of("miserable", "unhappy", "content", "happy", "joyful");
    public static final List<String> TIERS = List.of("hamlet", "village", "town", "city");

    /** Every group a conversation can pick from. */
    public static List<Group> all() {
        List<Group> out = new java.util.ArrayList<>();
        out.add(new Group("talk.open", OPEN_LINES));
        for (String s : List.of("plenty", "some", "low", "out")) out.add(new Group("business.stock." + s, BUSINESS_LINES));
        for (String s : List.of("flush", "short")) out.add(new Group("business.coin." + s, BUSINESS_LINES));
        for (String s : List.of("own", "none")) out.add(new Group("business.room." + s, BUSINESS_LINES));
        out.add(new Group("business.wares", BUSINESS_LINES));
        for (String s : List.of("child", "traveller", "idle", "skill.apprentice", "skill.journeyman", "skill.master",
                "founder", "settled")) out.add(new Group("self." + s, SELF_LINES));
        for (String m : MOODS) out.add(new Group("self.mood." + m, SELF_LINES));
        for (String s : List.of("none", "plain", "likes_you", "dislikes_you", "miserable", "joyful", "unhoused", "feud",
                "rich", "broke", "master", "founder")) out.add(new Group("gossip." + s, GOSSIP_LINES));
        out.add(new Group("me.stranger", ME_LINES));
        for (String r : REGARD) {
            out.add(new Group("me." + r, ME_LINES));
            out.add(new Group("me.town." + r, ME_LINES));
        }
        for (String s : List.of("none", "town", "also", "mine")) out.add(new Group("needs." + s, NEEDS_LINES));
        for (String t : TIERS) out.add(new Group("place." + t, PLACE_LINES));
        for (String s : List.of("warm", "cold", "again")) out.add(new Group("compliment." + s, COMPLIMENT_LINES));
        out.add(new Group("greet.stranger", GREET_LINES));
        for (String r : REGARD) if (!r.equals("neutral")) out.add(new Group("greet.regard." + r, GREET_LINES));
        for (String m : MOODS) if (!m.equals("content")) out.add(new Group("greet.mood." + m, GREET_LINES));
        for (String h : List.of("morning", "day", "evening", "night")) out.add(new Group("greet.time." + h, GREET_LINES));
        return out;
    }

    private ChatterLines() {}
}

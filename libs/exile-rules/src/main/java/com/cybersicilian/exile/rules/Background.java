package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.random.RandomGenerator;

/**
 * A starting background, picked once at Landfall (docs/characters.md): two skills start at level 5, a kit is handed
 * over, and one flaw is recorded on the character. The flaw can be bought off later for three perk points. The list
 * itself is data (Exile Core's backgrounds table), and the kit's items with it.
 *
 * @param group     the heading it is listed under on the creation sheet
 * @param headStart the two skills, or none: two are drawn at random ({@link #draw})
 * @param kitText   what the kit holds, in words
 */
public record Background(String id, String name, Group group, List<Skill> headStart, String kitText, String flaw,
                         String flawText) {
    /** What a background's people live by. */
    public enum Group {
        WARRIOR, ZEALOT, SPELLBLADE, MAGE, ADVENTURER, TRADE;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Group byId(String id) { return valueOf(id.trim().toUpperCase(Locale.ROOT)); }
    }

    /** How many skills a background starts. */
    public static final int HEAD_STARTS = 2;

    public Background {
        if (group == null) throw new IllegalArgumentException(id + ": a background belongs to a group");
        headStart = List.copyOf(headStart);
        if (!headStart.isEmpty() && headStart.size() != HEAD_STARTS) {
            throw new IllegalArgumentException(id + ": a background gives two skills a head start, or draws them");
        }
    }

    /** Whether its skills are drawn at random. */
    public boolean draws() { return headStart.isEmpty(); }

    /** The skills this character starts with: the background's two, or two different ones drawn from {@code pool}. */
    public List<Skill> draw(List<Skill> pool, RandomGenerator rng) {
        if (!draws()) return headStart;
        List<Skill> left = new ArrayList<>(pool);
        List<Skill> out = new ArrayList<>();
        while (out.size() < HEAD_STARTS && !left.isEmpty()) out.add(left.remove(rng.nextInt(left.size())));
        return Collections.unmodifiableList(out);
    }
}

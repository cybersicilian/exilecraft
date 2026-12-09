package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.random.RandomGenerator;

/**
 * A starting background, picked once at Landfall (docs/characters.md); the creation sheet calls it the class, and
 * its Background page is the life before the pod ({@link com.cybersicilian.exile.rules.character.Origin}): two skills start at level 5, a kit is handed
 * over, and one boon and one flaw come with it, from the same tables a character picks its own from. The flaw can be
 * bought off later for whole draft offers ({@link Draft#FLAW_BUYOFF_DRAFTS}). The list itself is data (Exile Core's backgrounds table), and the kit's items
 * with it.
 *
 * @param group     the heading it is listed under on the creation sheet
 * @param headStart the two skills, or none: two are drawn at random ({@link #draw})
 * @param kitText   what the kit holds, in words
 * @param boon      the feat it starts with, or empty: {@link #RANDOM_BOONS} are drawn when its skills are
 */
public record Background(String id, String name, Group group, List<Skill> headStart, String kitText, String flaw,
                         String flawText, String boon) {
    /** What a background's people live by. */
    public enum Group {
        WARRIOR, ZEALOT, SPELLBLADE, MAGE, ADVENTURER, TRADE, ROGUE, ODDBALL;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Group byId(String id) { return valueOf(id.trim().toUpperCase(Locale.ROOT)); }
    }

    /** How many skills a background starts. */
    public static final int HEAD_STARTS = 2;
    /** How many boons a background that draws its skills draws with them. */
    public static final int RANDOM_BOONS = 2;

    public Background {
        if (group == null) throw new IllegalArgumentException(id + ": a background belongs to a group");
        headStart = List.copyOf(headStart);
        if (!headStart.isEmpty() && headStart.size() != HEAD_STARTS) {
            throw new IllegalArgumentException(id + ": a background gives two skills a head start, or draws them");
        }
        if (boon == null) boon = "";
    }

    /** A background that starts with no boon. */
    public Background(String id, String name, Group group, List<Skill> headStart, String kitText, String flaw, String flawText) {
        this(id, name, group, headStart, kitText, flaw, flawText, "");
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

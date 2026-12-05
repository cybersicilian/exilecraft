package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Which skills nest under which superskill (Ian, 2 Dec 2026: "superskills" such as Combat, Magic and Criminal that
 * "nest smaller skills together logically" and "also gain XP and have perks", the skills grouped under each). A
 * superskill is a {@link Skill} with a level, a flat bonus, fixed unlocks and perks. Nothing trains it but the skills
 * under it: its XP is the average of theirs ({@link #xpOf}), so it reaches 99 exactly when all of them have (Ian, 2 Dec
 * 2026). It has no Legendary of its own. The tree itself is data (Exile Core's skills table);
 * these are the rules over it.
 */
public final class SkillTree {
    /** The superskill levels that raise where a newly found skill under it starts, and those starting levels. */
    static final int[] HEAD_START_AT = {20, 45, 70, 99}, HEAD_STARTS = {5, 10, 15, 20};

    public static final SkillTree EMPTY = new SkillTree(Map.of(), Map.of());

    /** Skills under a superskill that belong together. */
    public record Group(String id, String name, List<Skill> skills) {
        public Group { skills = List.copyOf(skills); }
    }

    /** A superskill and its groups, in order. */
    public record Superskill(Skill skill, List<Group> groups) {
        public Superskill { groups = List.copyOf(groups); }

        public List<Skill> skills() { return groups.stream().flatMap(g -> g.skills().stream()).toList(); }
    }

    private final Map<Skill, Superskill> supers;
    private final Map<Skill, Superskill> over;

    private SkillTree(Map<Skill, Superskill> supers, Map<Skill, Superskill> over) {
        this.supers = supers;
        this.over = over;
    }

    /** @throws IllegalArgumentException when a skill nests twice, or a superskill nests under another */
    public static SkillTree of(Collection<Superskill> superskills) {
        Map<Skill, Superskill> supers = new LinkedHashMap<>(), over = new LinkedHashMap<>();
        for (Superskill s : superskills) {
            if (supers.put(s.skill(), s) != null) throw new IllegalArgumentException(s.skill() + " is a superskill twice");
        }
        for (Superskill s : superskills) {
            for (Skill nested : s.skills()) {
                if (supers.containsKey(nested)) throw new IllegalArgumentException(nested + " is a superskill, so it can't nest under " + s.skill());
                Superskill other = over.put(nested, s);
                if (other != null) throw new IllegalArgumentException(nested + " nests under " + other.skill() + " and " + s.skill());
            }
        }
        return new SkillTree(Collections.unmodifiableMap(supers), Collections.unmodifiableMap(over));
    }

    /** Every superskill, in order. */
    public Collection<Superskill> superskills() { return supers.values(); }

    /** The superskill a skill nests under, or empty. */
    public Optional<Skill> over(Skill s) { return Optional.ofNullable(over.get(s)).map(Superskill::skill); }

    /** Every skill that nests under {@code superskill}; none for a skill that isn't one. */
    public List<Skill> under(Skill superskill) {
        Superskill s = supers.get(superskill);
        return s == null ? List.of() : s.skills();
    }

    /** The group a skill is in under its superskill, or empty. */
    public Optional<Group> group(Skill s) {
        Superskill above = over.get(s);
        return above == null ? Optional.empty() : above.groups().stream().filter(g -> g.skills().contains(s)).findFirst();
    }

    /** {@code all} as pages list them: each superskill, then its skills group by group, and the loose ones last. */
    public List<Skill> ordered(Collection<Skill> all) {
        Set<Skill> left = new LinkedHashSet<>(all);
        List<Skill> out = new ArrayList<>();
        for (Superskill s : supers.values()) {
            if (left.remove(s.skill())) out.add(s.skill());
            for (Skill nested : s.skills()) if (left.remove(nested)) out.add(nested);
        }
        out.addAll(left);
        return out;
    }

    /** The skills of {@code all} that are neither a superskill nor under one, so nothing is ever left off a page. */
    public List<Skill> loose(Collection<Skill> all) {
        List<Skill> out = new ArrayList<>();
        for (Skill s : all) if (!supers.containsKey(s) && !over.containsKey(s)) out.add(s);
        return out;
    }

    /** The level a newly found skill starts at under a superskill of {@code superLevel}: 1, then 5, 10, 15 and 20. */
    public static int startLevel(int superLevel) {
        int start = 1;
        for (int i = 0; i < HEAD_START_AT.length; i++) if (superLevel >= HEAD_START_AT[i]) start = HEAD_STARTS[i];
        return start;
    }

    /** The XP {@code p}'s superskill has: the average of the skills under it, each counted to 99 and no further. */
    public long xpOf(Progress p, Skill superskill) {
        List<Skill> under = under(superskill);
        long sum = 0;
        for (Skill s : under) sum += p.counted(s);
        return under.isEmpty() ? p.xp(superskill) : sum / under.size();
    }

    /** Brings a superskill to what its skills have come to, and says what that did. */
    public Progress.Gain settle(Progress p, Skill superskill) { return p.settle(superskill, xpOf(p, superskill)); }

    /**
     * Starts a newly found skill at the level its superskill gives it. As with a background's head start, the levels
     * skipped give no character XP until it is at 99. False when the skill is already found or starts at 1.
     */
    public boolean headStart(Progress p, Skill s) {
        Skill above = over(s).orElse(null);
        if (above == null || p.discovered(s)) return false;
        int start = startLevel(p.level(above));
        if (start <= 1) return false;
        p.startAt(s, start);
        return true;
    }

    /** {@link #seed}, for a new character: a superskill its starting skills open above level 1 began there. */
    public void open(Progress p) {
        seed(p);
        for (Superskill s : supers.values()) p.markStart(s.skill());
    }

    /** Brings every superskill to what its skills have come to, on load. */
    public void seed(Progress p) {
        for (Superskill s : supers.values()) {
            long xp = xpOf(p, s.skill());
            if (xp != p.xp(s.skill())) settle(p, s.skill());
        }
    }
}

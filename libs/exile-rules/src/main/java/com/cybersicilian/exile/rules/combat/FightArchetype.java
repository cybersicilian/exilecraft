package com.cybersicilian.exile.rules.combat;

import com.cybersicilian.exile.rules.Skill;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToLongFunction;

/**
 * How a player fights, read from what they have trained (docs/progression/combat-classes.md § The four archetypes):
 * each archetype owns two Fight skills, its weapon skill and its group role's. Throwing and Siegecraft are shared by
 * all and count for none. There is no class pick, so the archetype a player "is" is only ever the one whose skills
 * hold the most XP: the most-trained archetype, which picks a boss's trophy part for them (#2984).
 */
public enum FightArchetype {
    /** Swords, axes, maces, hammers in hand; its group role is the Sentinel. */
    MELEE(Skill.WARRIOR, Skill.SENTINEL),
    /** Bows, crossbows, slings and guns; the Trapper is Archery's branch. */
    RANGED(Skill.ARCHERY, Skill.GUNNERY),
    /** Foci and tomes; its group role is the Healer (Warding). */
    MAGIC(Skill.CHANNELING, Skill.WARDING),
    /** Constructs, sentries and whips; its group role is the Bard (Performance). */
    SUMMONING(Skill.SUMMONING, Skill.PERFORMANCE);

    private final List<Skill> skills;

    FightArchetype(Skill... skills) {
        this.skills = List.of(skills);
    }

    /** The two Fight skills this archetype trains. */
    public List<Skill> skills() { return skills; }

    /** Lower-case id, as data names it ({@code "melee"}). */
    public String id() { return name().toLowerCase(Locale.ROOT); }

    /** The archetype {@code id} names, case-insensitive; empty for an unknown or missing one. */
    public static Optional<FightArchetype> byId(String id) {
        if (id == null) return Optional.empty();
        for (FightArchetype a : values()) if (a.id().equalsIgnoreCase(id.trim())) return Optional.of(a);
        return Optional.empty();
    }

    /** The XP this archetype's skills hold together, by {@code xp} (a player's XP per skill). */
    public long xp(ToLongFunction<Skill> xp) {
        long sum = 0;
        for (Skill s : skills) sum += Math.max(0, xp.applyAsLong(s));
        return sum;
    }

    /**
     * The archetypes whose skills hold the most XP. Usually one; a tie gives every archetype in it, so an even-handed
     * player is never left out. Empty when no archetype skill has any XP: a player who hasn't fought takes the boss's
     * material and core like anyone whose archetype the trophy isn't.
     */
    public static Set<FightArchetype> mostTrained(ToLongFunction<Skill> xp) {
        long best = 0;
        Set<FightArchetype> out = EnumSet.noneOf(FightArchetype.class);
        for (FightArchetype a : values()) {
            long held = a.xp(xp);
            if (held <= 0 || held < best) continue;
            if (held > best) {
                out.clear();
                best = held;
            }
            out.add(a);
        }
        return out;
    }

    /** Whether this is (one of) the player's most-trained archetypes. */
    public boolean mostTrainedBy(ToLongFunction<Skill> xp) {
        return mostTrained(xp).contains(this);
    }
}

package com.cybersicilian.exile.rules.work;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.UUID;

/**
 * A resident's background and interests. XP lives in the ordinary per-skill ledger. Identity, never job,
 * town or roster order, determines which skills come easily. Keep the roll order stable for old saves.
 * A skilled hand may be more excited about a second craft than their current one.
 */
public record WorkerSkills(String experienced, String promising, String familiar) {
    /** In display order, also the pool for the first skill. Every crew has a useful first-day specialty. */
    public static final List<String> FIELD = List.of(Skill.CONSTRUCTION.id(), Skill.LOGGING.id(),
            Skill.MINING.id(), Skill.AGILITY.id(), Skill.FARMING.id(), Skill.FORAGING.id());
    private static final List<String> OTHER = List.of(Skill.COOKING.id(), Skill.SMITHING.id(),
            Skill.ENGINEERING.id(), Skill.TAILORING.id(), Skill.ALCHEMY.id(), Skill.ARCHERY.id(),
            Skill.EXPLORATION.id(), Skill.ARCANA.id(), "gardening", "preserving", "pottery", "reading");

    public static WorkerSkills of(UUID id) {
        long seed = id.getMostSignificantBits() ^ Long.rotateLeft(id.getLeastSignificantBits(), 21);
        SplittableRandom roll = new SplittableRandom(seed);
        var choices = new ArrayList<>(FIELD);
        String experienced = choices.remove(roll.nextInt(choices.size()));
        String promising = choices.remove(roll.nextInt(choices.size()));
        choices.addAll(OTHER);
        String familiar = choices.get(roll.nextInt(choices.size()));
        return new WorkerSkills(experienced, promising, familiar);
    }

    /** Admission or coming of age. Never overwrite a recorded value, including a child's lessons. */
    public void prepare(Map<String, Long> xp) {
        xp.putIfAbsent(experienced, XpCurve.xpForLevel(10));
        xp.putIfAbsent(promising, XpCurve.xpForLevel(6));
        xp.putIfAbsent(familiar, XpCurve.xpForLevel(4));
    }

    /** Only practice benefits from interest. Grants, lessons and refunds keep their exact amounts. */
    public int learning(String skill) {
        if (promising.equals(skill)) return 3;
        if (experienced.equals(skill) || familiar.equals(skill)) return 2;
        return 1;
    }

    /** A loaded worker can pick up the pace, with diminishing returns to protect path following. */
    public static double carryFactor(int level) {
        int progress = Math.max(1, Math.min(XpCurve.MAX_LEVEL, level)) - 1;
        return 1 + 0.30 * Math.sqrt((double) progress / (XpCurve.MAX_LEVEL - 1));
    }
}

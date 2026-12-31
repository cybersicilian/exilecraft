package com.cybersicilian.exile.rules.spellcraft;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * School mastery (Skyrim's schools, D&D's arcane traditions; docs/progression/spellcraft.md, Mastery). Every cast
 * banks marks in the schools of the cards it played, as many as the card's circle. Four thresholds make you an
 * Apprentice, Adept, Expert and Master of a school. Swearing a tradition halves that school's thresholds; swearing
 * another later costs the marks above Adept in the old one. Channeling stays the one casting skill: marks are a count
 * beside it. A value: every change returns a new Mastery.
 */
public final class Mastery {
    /** The ranks, with the marks each one takes. */
    public enum Rank {
        NOVICE(0), APPRENTICE(100), ADEPT(400), EXPERT(1200), MASTER(3000);

        private final int marks;

        Rank(int marks) { this.marks = marks; }

        public int marks() { return marks; }
    }

    /** The Channeling level at which a tradition can be sworn. */
    public static final int TRADITION_LEVEL = 50;

    private final Map<School, Integer> marks;
    private final Optional<School> tradition;

    private Mastery(Map<School, Integer> marks, Optional<School> tradition) {
        EnumMap<School, Integer> m = new EnumMap<>(School.class);
        m.putAll(marks);
        this.marks = m;
        this.tradition = tradition;
    }

    public static Mastery none() { return new Mastery(Map.of(), Optional.empty()); }

    public static Mastery of(Map<School, Integer> marks, Optional<School> tradition) { return new Mastery(marks, tradition); }

    public int marks(School s) { return marks.getOrDefault(s, 0); }

    public Map<School, Integer> allMarks() { return Map.copyOf(marks); }

    public Optional<School> tradition() { return tradition; }

    /** Marks banked for casting one card of this circle in these schools (each school gets the full count). */
    public Mastery cast(Card.Payload card) {
        Mastery m = this;
        for (School s : card.schoolTags()) m = m.add(s, card.circle());
        return m;
    }

    public Mastery add(School s, int n) {
        if (n < 0) throw new IllegalArgumentException("marks only go up by casting");
        EnumMap<School, Integer> m = new EnumMap<>(School.class);
        m.putAll(marks);
        m.merge(s, n, Integer::sum);
        return new Mastery(m, tradition);
    }

    /** The marks a rank takes in this school: half, in your tradition's school. */
    public int threshold(School s, Rank r) {
        return tradition.filter(s::equals).isPresent() ? r.marks() / 2 : r.marks();
    }

    public Rank rank(School s) {
        Rank best = Rank.NOVICE;
        for (Rank r : Rank.values()) if (marks(s) >= threshold(s, r)) best = r;
        return best;
    }

    /** How many times a fight your Master verb works in this school: twice in your tradition. */
    public int masterUses(School s) {
        if (rank(s) != Rank.MASTER) return 0;
        return tradition.filter(s::equals).isPresent() ? 2 : 1;
    }

    /**
     * Swear to a school's tradition (at Channeling {@value #TRADITION_LEVEL} or more). Swearing again trims the old
     * school's marks to its Adept threshold, so its Expert and Master ranks are lost.
     */
    public Mastery swear(School s, int channeling) {
        if (channeling < TRADITION_LEVEL) throw new IllegalStateException("a tradition is sworn at Channeling " + TRADITION_LEVEL);
        EnumMap<School, Integer> m = new EnumMap<>(School.class);
        m.putAll(marks);
        tradition.filter(old -> old != s).ifPresent(old -> m.computeIfPresent(old, (k, v) -> Math.min(v, Rank.ADEPT.marks())));
        return new Mastery(m, Optional.of(s));
    }
}

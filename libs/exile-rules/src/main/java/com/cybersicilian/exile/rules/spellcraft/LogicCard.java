package com.cybersicilian.exile.rules.spellcraft;

/**
 * A logic card (docs/progression/spellcraft.md, § 2a; #1477): a deck card that decides. It carries one {@link Check},
 * written plain or inverted, and Repeat carries how many times it may play (2 to 5).
 *
 * <ul>
 *   <li>Branch takes two units: the first plays if the subject passes, the second if it fails.</li>
 *   <li>When is a Branch without a fallback. It takes one unit and skips it if the test fails.</li>
 *   <li>Seek takes one unit and moves its origin to the nearest thing that passes, aimed at it.</li>
 *   <li>Repeat takes one unit and plays it again each beat while the subject still passes, up to {@code count}.</li>
 * </ul>
 */
public record LogicCard(Kind kind, Check check, boolean inverted, int count) implements Card {
    /** Repeat's longest run. */
    public static final int MAX_REPEAT = 5;

    public enum Kind {
        BRANCH(6), SEEK(6), REPEAT(7), WHEN(6);

        /** Branch and When are two settings of the same physical card. */
        public Kind family() { return this == WHEN ? BRANCH : this; }

        private final int openAct;

        Kind(int openAct) { this.openAct = openAct; }

        public int openAct() { return openAct; }
    }

    public LogicCard {
        if (kind == Kind.REPEAT ? count < 2 || count > MAX_REPEAT : count != 1)
            throw new IllegalArgumentException("Repeat plays 2 to " + MAX_REPEAT + " times; Branch and Seek count 1");
    }

    /** A write can change the choice, but cannot turn e.g. a Seek into a later-act Repeat. */
    public boolean canWrite(LogicCard choice) {
        return kind.family() == choice.kind.family();
    }

    public LogicCard withCheck(Check test) { return new LogicCard(kind, test, inverted, count); }

    /** A fresh card of this kind: Foe, plain, and Repeat at two. */
    public static LogicCard blank(Kind kind) {
        return new LogicCard(kind, Check.FOE, false, kind == Kind.REPEAT ? 2 : 1);
    }

    public int openAct() { return kind.openAct(); }

    public boolean passes(Subject s) { return check.passes(s, inverted); }

    /** The same card with its next check. */
    public LogicCard nextCheck() { return withCheck(check.next()); }

    /**
     * The same card with its next setting: Branch and Seek flip plain and inverted; Repeat steps its count 2 to 5,
     * then the same counts inverted, then back to plain two.
     */
    public LogicCard nextSetting() {
        if (kind != Kind.REPEAT) return new LogicCard(kind, check, !inverted, count);
        if (count < MAX_REPEAT) return new LogicCard(kind, check, inverted, count + 1);
        return new LogicCard(kind, check, !inverted, 2);
    }

    /** How much this card adds to its cast's circle: one, and one more for each repetition past a Repeat's second. */
    public int raises() { return 1 + Math.max(0, count - 2); }
}

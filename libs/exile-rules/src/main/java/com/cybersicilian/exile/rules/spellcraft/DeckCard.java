package com.cybersicilian.exile.rules.spellcraft;

/**
 * The deck cards: cards that make no spell of their own but change how the cards after them go off (Noita's
 * multicasts, triggers and timers; docs/progression/spellcraft.md, Cards and decks). Each opens at an act and says
 * whether it raises the circle of the cast it's in.
 */
public enum DeckCard implements Card {
    /** The next two units go off together. */
    TWIN(3, true),
    /** The next three units go off together. */
    TRIPLE(5, true),
    /** Of the next two units, the second goes off from where the first's spell hits. */
    TRIGGER(3, true),
    /** Of the next two units, the second goes off from where the first's spell is after a beat. */
    TIMER(3, true),
    /** Of the next two units, the second goes off where the first's spell ends. */
    EXPIRY(5, true),
    /** The next unit's spells spread in a fan instead of flying in a line. */
    FAN(5, false),
    /** A copy of the deck's first payload. */
    ECHO(8, false),
    /** A copy of the deck's last payload. */
    LAST_ECHO(8, false),
    /** The next unit goes off three times, each at a third of its strength. */
    DIVIDE(9, false);

    private final int openAct;
    private final boolean raisesCircle;

    DeckCard(int openAct, boolean raisesCircle) {
        this.openAct = openAct;
        this.raisesCircle = raisesCircle;
    }

    public int openAct() { return openAct; }

    /** Whether this card adds one to the circle of the cast it's in. */
    public boolean raisesCircle() { return raisesCircle; }

    /** How many units after this card it takes (0 for the echoes, which stand in for a payload). */
    public int takes() {
        return switch (this) {
            case TWIN, TRIGGER, TIMER, EXPIRY -> 2;
            case TRIPLE -> 3;
            case FAN, DIVIDE -> 1;
            case ECHO, LAST_ECHO -> 0;
        };
    }
}

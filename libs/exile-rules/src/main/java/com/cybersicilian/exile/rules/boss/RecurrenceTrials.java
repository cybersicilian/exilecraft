package com.cybersicilian.exile.rules.boss;

/** Face assignments on one crown charger. The launch latches the selection for the whole run. */
public final class RecurrenceTrials {
    public static final int PAIR = 1;
    public static final int INHERIT = 2;
    public static final int EVOLVED = 4;
    public static final int ALL = PAIR | INHERIT | EVOLVED;

    private RecurrenceTrials() {}

    public static int reward(int mask) {
        if ((mask & ~ALL) != 0) throw new IllegalArgumentException("Unknown Recurrence challenge");
        return mask == ALL ? 5 : 1 + Integer.bitCount(mask);
    }
}

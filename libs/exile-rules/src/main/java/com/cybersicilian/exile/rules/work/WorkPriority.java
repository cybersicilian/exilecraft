package com.cybersicilian.exile.rules.work;

/** Shared scale for eligible tasks and workplaces. Do not reorder the constants in saved work plans. */
public enum WorkPriority {
    NORMAL(2), FIRST(1), LAST(3), OFF(0);

    public final int number;
    WorkPriority(int number) { this.number = number; }

    public WorkPriority step(int direction) {
        return fromNumber(Math.floorMod(number + Integer.signum(direction), 4));
    }

    public static boolean valid(int value) { return value >= 0 && value <= 3; }

    public static WorkPriority fromNumber(int value) {
        return switch (value) {
            case 0 -> OFF;
            case 1 -> FIRST;
            case 3 -> LAST;
            default -> NORMAL;
        };
    }
}

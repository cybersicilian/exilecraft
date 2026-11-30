package com.cybersicilian.exile_commons.town;

/** A townsperson's feeling toward one player, -100 (hostile) to 100 (devoted). */
public final class Relationship {
    public enum Level {
        HOSTILE(-100), WARY(-50), NEUTRAL(0), FRIENDLY(25), TRUSTED(60), DEVOTED(90);

        public final int from;

        Level(int from) {
            this.from = from;
        }
    }

    /** What moves a relationship, and by how much. */
    public enum Event {
        TRADE(1), COURTED(3), WORK_ORDER_DONE(8), LIKED_GIFT(5), DEFENDED_TOWN(10), RELIEF(12), DAILY_DRIFT(0),
        BROKEN_ORDER(-10), COUNTERFEIT(-20), THEFT(-25), PARTED(-30), HARMED(-40), TOWN_STARVED(-3);

        public final int delta;

        Event(int delta) {
            this.delta = delta;
        }
    }

    private Relationship() {
    }

    public static int apply(int value, Event event) {
        if (event == Event.DAILY_DRIFT) {
            // Feelings fade slowly toward neutral.
            return value > 0 ? value - 1 : value < 0 ? value + 1 : 0;
        }
        return clamp(value + event.delta);
    }

    public static Level level(int value) {
        Level out = Level.HOSTILE;
        for (Level l : Level.values()) {
            if (value >= l.from) {
                out = l;
            }
        }
        return out;
    }

    /** Price factor for this player: 0.8 at devoted (100), 1.2 at hostile (-100). */
    public static double priceFactor(int value) {
        return 1.0 - clamp(value) / 500.0;
    }

    public static int clamp(int v) {
        return Math.max(-100, Math.min(100, v));
    }
}

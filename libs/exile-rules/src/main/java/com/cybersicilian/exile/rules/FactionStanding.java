package com.cybersicilian.exile.rules;

/**
 * A town's standing with one faction (an invasion force, docs/mob-uses-and-factions.md § 4; Ian's call of 30 Nov:
 * reputation by trade and gifts, not a truce step). Pure rule, no Minecraft. Standing runs from {@link #MIN} to
 * {@link #MAX} and starts at the faction file's {@code start}. Trade and gifts of the faction's wants raise it; a member
 * killed on or near the town's land lowers it, a resident or recruit more. A locked faction (the Hush, the Gleaning, the
 * Cinder Host) is hostile whatever happens.
 *
 * <p>Gifts count only so many a day per town and faction ({@link Tuning#giftsPerDay}), so standing is earned over days
 * of visits rather than bought with one stack.
 */
public final class FactionStanding {
    public static final int MIN = -100, MAX = 100;

    private FactionStanding() {
    }

    /** What the standing means at the town. */
    public enum Tier {
        /** Bands come as now, and the muster when unlocked. */
        HOSTILE,
        /** Members ignore the town unless struck; bands still come. */
        WARY,
        /** No bands and no muster at this town; one member may move in as a resident. */
        FRIENDLY,
        /** As friendly, and its fighters may be enlisted into squads. */
        ALLIED;

        /** Whether this tier spares the town the faction's bands and invasions. */
        public boolean spares() {
            return this == FRIENDLY || this == ALLIED;
        }

        /** Whether members leave the town be until struck. */
        public boolean ignores() {
            return this != HOSTILE;
        }
    }

    /** What moved the standing. */
    public enum Event {
        /** A barter with a member, or a sale at the faction resident's shop. */
        TRADE,
        /** A member given one of the faction's wants. */
        GIFT,
        /** A member killed on or near the town's land. */
        MEMBER_KILLED,
        /** The faction's resident at the town killed. */
        RESIDENT_KILLED,
        /** One of the faction's fighters enlisted in a town squad killed. */
        RECRUIT_KILLED
    }

    /**
     * The numbers. Defaults (docs/progression/design-calls-sweep-1130.md): hostile below −25, friendly from 25, allied
     * from 60; a trade +2, a gift +5 (three a day), a member's death −10, a resident's or recruit's −30.
     */
    public record Tuning(int hostileBelow, int friendlyAt, int alliedAt, int trade, int gift, int giftsPerDay,
                         int memberKilled, int residentKilled, int recruitKilled) {
        public static final Tuning DEFAULTS = new Tuning(-25, 25, 60, 2, 5, 3, 10, 30, 30);

        /** The change one event makes (gifts past the day's allowance make none). */
        public int delta(Event e, int giftsToday) {
            return switch (e) {
                case TRADE -> trade;
                case GIFT -> giftsToday < giftsPerDay ? gift : 0;
                case MEMBER_KILLED -> -memberKilled;
                case RESIDENT_KILLED -> -residentKilled;
                case RECRUIT_KILLED -> -recruitKilled;
            };
        }
    }

    /** A standing's tier; a locked faction is always hostile. */
    public static Tier tier(int standing, boolean locked, Tuning t) {
        if (locked || standing < t.hostileBelow()) return Tier.HOSTILE;
        if (standing >= t.alliedAt()) return Tier.ALLIED;
        if (standing >= t.friendlyAt()) return Tier.FRIENDLY;
        return Tier.WARY;
    }

    /** The standing a town begins with: the file's {@code start}, clamped; a locked faction's is {@link #MIN}. */
    public static int start(int fileStart, boolean locked) {
        return locked ? MIN : clamp(fileStart);
    }

    /** What one event leaves the standing at. A locked faction never moves. */
    public static Change apply(int standing, Event e, int giftsToday, boolean locked, Tuning t) {
        Tier before = tier(standing, locked, t);
        int after = locked ? standing : clamp(standing + t.delta(e, giftsToday));
        return new Change(standing, after, before, tier(after, locked, t));
    }

    /** A standing lifted to at least {@code floor} (Umvuthi's fall lifts the Umvuthana to wary). Locked never moves. */
    public static Change lift(int standing, int floor, boolean locked, Tuning t) {
        int after = locked ? standing : Math.max(standing, clamp(floor));
        return new Change(standing, after, tier(standing, locked, t), tier(after, locked, t));
    }

    /** One step of standing; {@link #crossed} says when the town's Chronicle should note it. */
    public record Change(int before, int after, Tier from, Tier to) {
        public boolean crossed() {
            return from != to;
        }

        public boolean moved() {
            return before != after;
        }
    }

    private static int clamp(int v) {
        return Math.max(MIN, Math.min(MAX, v));
    }
}

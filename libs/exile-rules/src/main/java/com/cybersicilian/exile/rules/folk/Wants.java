package com.cybersicilian.exile.rules.folk;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.TreeMap;
import java.util.UUID;

/**
 * What a townsperson hopes for (#1899, docs/plans/npc-deepening.md phase 2): each grown person holds one want from a
 * closed list, and every want is met by something the town already does: their trade's skill, a room built, a tie
 * formed, a house improved, the town growing, the stores holding their dish, a rival bested or gone. Pure rules: the
 * game reads each person into a {@link Self} once a day and keeps the {@link State} this hands back.
 *
 * <p>At most one want in five is rivalrous (Ian's call (b) in the plan), and never against someone who already holds
 * a rivalrous want against the one wanting: two people in a town never want each other bested or gone at once.
 */
public final class Wants {
    /** The trade level a {@link Kind#MASTERY} want is met at. */
    public static final int MASTER_LEVEL = 50;
    /** What a home must be worth for {@link Kind#HOME}. */
    public static final double HOME_WORTH = 70;
    /** Friends in town for {@link Kind#FRIENDS}. */
    public static final int FRIENDS = 2;
    /** Days running their liked dish must be in the town's stores for {@link Kind#DISH}. */
    public static final int DISH_DAYS = 5;
    /** A met want is remembered at this weight, fading over {@link #MET_DAYS}. */
    public static final int MET_WEIGHT = 8;
    public static final int MET_DAYS = 30;
    /** Days after a want is met before the next is drawn: a season (a year is 168 days, {@link Ageing#ELDER_AT}). */
    public static final int NEXT_AFTER_DAYS = 42;
    /** One want in this many may be rivalrous. */
    public static final int RIVALROUS_ONE_IN = 5;

    private Wants() {}

    public enum Kind {
        /** Reach {@link #MASTER_LEVEL} in their trade. */
        MASTERY,
        /** The town builds the room they like. */
        ROOM,
        /** Someone to take up with. */
        COUPLE,
        /** A child of their own. */
        CHILD,
        /** {@link #FRIENDS} friends in town. */
        FRIENDS,
        /** A home worth {@link #HOME_WORTH}. */
        HOME,
        /** The town reaches its next tier. */
        TIER,
        /** Their liked dish in the stores {@link #DISH_DAYS} days running. */
        DISH,
        /** Hold more coin than a rival. */
        OUT_EARN,
        /** See a rival leave town. */
        RIVAL_GONE;

        public boolean rivalrous() {
            return this == OUT_EARN || this == RIVAL_GONE;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Kind byId(String id) {
            for (Kind k : values()) if (k.id().equals(id)) return k;
            return null;
        }
    }

    /**
     * One want.
     *
     * @param rival  whom a rivalrous want is about, else null
     * @param detail what they name when they say it: the trade, the room, the dish, the rival's name; "" for the rest
     * @param since  the day it was drawn
     * @param mark   what it is measured from: the town's tier when a {@link Kind#TIER} want was drawn, the days running
     *               a {@link Kind#DISH} has been in the stores; 0 for the rest
     */
    public record Want(Kind kind, UUID rival, String detail, long since, int mark) {
        public Want {
            detail = detail == null ? "" : detail;
        }
    }

    /** A rival living in the same town: their name and the coin they hold. */
    public record Rival(String name, long purse) {}

    /**
     * One person today, as the wants read them.
     *
     * @param trade      their trade's id, "" for none
     * @param tradeLevel their level in that trade's skill
     * @param likedRoom  the room type they like, "" for none
     * @param roomStands whether the town has that room
     * @param coupled    whether they have a partner (a couple tie or a spouse)
     * @param parent     whether they have a child
     * @param friends    friends living in town
     * @param homeWorth  what their home is worth (0 unhoused)
     * @param tier       the town's tier, counted from 0
     * @param topTier    whether the town has no higher tier to reach
     * @param likedDish  the dish they like, as they call it; "" for none
     * @param dishInStock whether the town's stores hold it today
     * @param purse      their own coin
     * @param rivals     their rivals living in town, by id
     */
    public record Self(UUID id, String trade, int tradeLevel, String likedRoom, boolean roomStands, boolean coupled,
                       boolean parent, int friends, double homeWorth, int tier, boolean topTier, String likedDish,
                       boolean dishInStock, long purse, Map<UUID, Rival> rivals) {
        public Self {
            trade = trade == null ? "" : trade;
            likedRoom = likedRoom == null ? "" : likedRoom;
            likedDish = likedDish == null ? "" : likedDish;
            rivals = new TreeMap<>(rivals);   // a fixed order, so a draw replays the same
        }
    }

    /** What one person carries between days: the want they hold (or null) and the day their last one was met (-1). */
    public record State(Want want, long metOn) {
        public static final State NONE = new State(null, -1);
    }

    /** A day's outcome: the state to keep, and the want that was met today, if one was. */
    public record Step(State state, Optional<Want> met) {}

    /** Whether today meets the want. */
    public static boolean met(Want w, Self s) {
        return switch (w.kind()) {
            case MASTERY -> s.trade().equals(w.detail()) && s.tradeLevel() >= MASTER_LEVEL;
            case ROOM -> s.likedRoom().equals(w.detail()) && s.roomStands();
            case COUPLE -> s.coupled();
            case CHILD -> s.parent();
            case FRIENDS -> s.friends() >= FRIENDS;
            case HOME -> s.homeWorth() >= HOME_WORTH;
            case TIER -> s.tier() > w.mark();
            case DISH -> w.mark() >= DISH_DAYS;
            case OUT_EARN -> s.rivals().containsKey(w.rival()) && s.purse() > s.rivals().get(w.rival()).purse();
            case RIVAL_GONE -> !s.rivals().containsKey(w.rival());
        };
    }

    /**
     * Whether the want can no longer come true as it was drawn, so another is drawn in its place: they changed trade,
     * came to like another room or dish, lost the partner a child was hoped for with, or the rival they meant to
     * out-earn is gone.
     */
    public static boolean lapsed(Want w, Self s) {
        return switch (w.kind()) {
            case MASTERY -> !s.trade().equals(w.detail());
            case ROOM -> !s.likedRoom().equals(w.detail());
            case CHILD -> !s.coupled() && !s.parent();
            case DISH -> !s.likedDish().equals(w.detail());
            case OUT_EARN -> !s.rivals().containsKey(w.rival());
            case COUPLE, FRIENDS, HOME, TIER, RIVAL_GONE -> false;
        };
    }

    /** The want after today is counted: a dish's days running rise while it is in the stores and start over when not. */
    public static Want counted(Want w, Self s) {
        if (w.kind() != Kind.DISH) return w;
        return new Want(w.kind(), w.rival(), w.detail(), w.since(), s.dishInStock() ? w.mark() + 1 : 0);
    }

    /** The kindly wants open to this person today: those not yet true and within reach. */
    static List<Want> kindly(Self s, long day) {
        List<Want> out = new ArrayList<>();
        if (!s.trade().isEmpty() && s.tradeLevel() < MASTER_LEVEL) out.add(new Want(Kind.MASTERY, null, s.trade(), day, 0));
        if (!s.likedRoom().isEmpty() && !s.roomStands()) out.add(new Want(Kind.ROOM, null, s.likedRoom(), day, 0));
        if (!s.coupled()) out.add(new Want(Kind.COUPLE, null, "", day, 0));
        if (s.coupled() && !s.parent()) out.add(new Want(Kind.CHILD, null, "", day, 0));
        if (s.friends() < FRIENDS) out.add(new Want(Kind.FRIENDS, null, "", day, 0));
        if (s.homeWorth() < HOME_WORTH) out.add(new Want(Kind.HOME, null, "", day, 0));
        if (!s.topTier()) out.add(new Want(Kind.TIER, null, "", day, s.tier()));
        if (!s.likedDish().isEmpty()) out.add(new Want(Kind.DISH, null, s.likedDish(), day, 0));
        return out;
    }

    /**
     * The rivalrous wants open to this person: about a rival in town who holds no rivalrous want against them.
     *
     * @param held the wants the town's people hold now, by who holds them
     */
    static List<Want> rivalrous(Self s, Map<UUID, Want> held, long day) {
        List<Want> out = new ArrayList<>();
        for (Map.Entry<UUID, Rival> e : s.rivals().entrySet()) {
            Want theirs = held.get(e.getKey());
            if (theirs != null && theirs.kind().rivalrous() && s.id().equals(theirs.rival())) continue;
            if (e.getValue().purse() >= s.purse()) out.add(new Want(Kind.OUT_EARN, e.getKey(), e.getValue().name(), day, 0));
            out.add(new Want(Kind.RIVAL_GONE, e.getKey(), e.getValue().name(), day, 0));
        }
        return out;
    }

    /**
     * Draws a want: one time in {@link #RIVALROUS_ONE_IN} a rivalrous one when any is open, else a kindly one; empty
     * when nothing is left to hope for.
     */
    public static Optional<Want> draw(Self s, Map<UUID, Want> held, long day, Random r) {
        boolean spite = r.nextInt(RIVALROUS_ONE_IN) == 0;
        List<Want> pool = spite ? rivalrous(s, held, day) : List.of();
        if (pool.isEmpty()) pool = kindly(s, day);
        return pool.isEmpty() ? Optional.empty() : Optional.of(pool.get(r.nextInt(pool.size())));
    }

    /**
     * One day for one grown person: a held want is counted and, when met, handed back and put down (the next is drawn
     * {@link #NEXT_AFTER_DAYS} later); a lapsed one is replaced at once; someone with none, and no fresh joy, draws one.
     *
     * @param held the wants the town's people hold now, by who holds them (this person's own is ignored)
     */
    public static Step day(State st, Self s, Map<UUID, Want> held, long day, Random r) {
        Want w = st.want();
        if (w != null) {
            w = counted(w, s);
            if (met(w, s)) return new Step(new State(null, day), Optional.of(w));
            if (!lapsed(w, s)) return new Step(new State(w, st.metOn()), Optional.empty());
        } else if (st.metOn() >= 0 && day - st.metOn() < NEXT_AFTER_DAYS) {
            return new Step(st, Optional.empty());
        }
        return new Step(new State(draw(s, held, day, r).orElse(null), st.metOn()), Optional.empty());
    }
}

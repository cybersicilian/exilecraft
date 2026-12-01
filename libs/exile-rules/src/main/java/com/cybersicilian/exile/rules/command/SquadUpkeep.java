package com.cybersicilian.exile.rules.command;

import com.cybersicilian.exile.rules.work.Wages;

/**
 * A squad soldier's upkeep (#1049): joining a squad is enlisting, so once a day it eats one food and draws its wage.
 * Each is kept like a station worker's pay ({@link Wages.Account}): a day is settled once it is met, a failed day
 * counts once however often it is tried, and meeting it later that day clears the streak. After
 * {@link Wages#QUIT_AFTER} unfed or unpaid days in a row the soldier leaves its squad. Days it spends unloaded are
 * not charged: it is only settled while it is about.
 */
public record SquadUpkeep(Wages.Account food, Wages.Account pay) {
    /** How a soldier stands today, for the roster. */
    public enum Status { OK, UNFED, UNPAID }

    /** Joined on {@code day}: today's food and wage are due. */
    public static SquadUpkeep joined(long day) {
        return new SquadUpkeep(Wages.Account.hired(day), Wages.Account.hired(day));
    }

    public boolean fedOn(long day) {
        return food.paidOn(day);
    }

    public boolean paidOn(long day) {
        return pay.paidOn(day);
    }

    /** Whether today still asks for anything (so the stores and crate are only looked at when it does). */
    public boolean due(long day) {
        return !fedOn(day) || !paidOn(day);
    }

    /**
     * Today's upkeep, where {@code fed} and {@code paid} say whether the food and wage were there to take (ignored
     * for a part already met today). {@code leaves} is true on the day the third miss in a row of either comes.
     */
    public Settled settle(long day, boolean fed, boolean paid) {
        Wages.Settled f = food.settle(day, fed), p = pay.settle(day, paid);
        boolean quit = f.outcome() == Wages.Outcome.QUIT || p.outcome() == Wages.Outcome.QUIT;
        return new Settled(new SquadUpkeep(f.account(), p.account()), quit, f.newMiss(), p.newMiss());
    }

    /** What the roster shows: unfed before unpaid while either of today's is missed, else fine. */
    public Status status(long day) {
        if (!fedOn(day) && food.missedDay() >= day) return Status.UNFED;
        if (!paidOn(day) && pay.missedDay() >= day) return Status.UNPAID;
        return Status.OK;
    }

    /** The upkeep after a day's settling, whether the soldier leaves, and which part was missed anew (for the cue). */
    public record Settled(SquadUpkeep upkeep, boolean leaves, boolean newlyUnfed, boolean newlyUnpaid) {}
}

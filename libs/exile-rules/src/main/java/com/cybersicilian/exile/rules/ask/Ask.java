package com.cybersicilian.exile.rules.ask;

import java.util.Collection;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * One thing someone in the world asks of the players (#2490 M4): the reeve's delivery and relief asks, a specialist's
 * commission, a wanted notice's bounty, a monster hunt, a calling, an Exile AI undertaking, an everyday errand (#2279),
 * a place to clear (a raid chief's camp, a delve's heart; #2726).
 * Every quest giver reads as asks, so the mark over their head, the board's page and the party's share are decided once
 * here and in Exile Core's {@code Asks}, never per system. Each system keeps its own save and adapts its asks to this.
 *
 * @param id     unique within its kind (the system's own id)
 * @param giver  who asks: a townsperson's entity id, or null for a board with no one behind it
 * @param town   the town the ask is posted in, or null
 * @param want   what is wanted, as the system names it (a commodity, a brief id, a wanted character)
 * @param amount how many are wanted (1 for a one-off)
 * @param done   how many have come in
 * @param due    the last day it stands (inclusive), or {@link Long#MAX_VALUE}
 * @param stars  how big a job it is, 1 to 5 ({@link Stars}), or 0 for an ask its source doesn't rate
 */
public record Ask(Kind kind, String id, UUID giver, UUID town, String want, int amount, int done, long due, int stars) {
    /** An unrated ask, as sources that don't rate their asks make them. */
    public Ask(Kind kind, String id, UUID giver, UUID town, String want, int amount, int done, long due) {
        this(kind, id, giver, town, want, amount, done, due, 0);
    }

    /** The same ask with {@code n} come in so far. */
    public Ask withDone(int n) {
        return new Ask(kind, id, giver, town, want, amount, n, due, stars);
    }

    /** What sort of ask; its order is the board's (relief first). */
    public enum Kind { RELIEF, DELIVERY, ERRAND, COMMISSION, BOUNTY, HUNT, CALLING, UNDERTAKING, CLEAR }

    /**
     * Who is credited when an ask is met (#1847). Ian's card of 2026-12-02: a party shares questlines and bounties, so
     * those credit every member ({@link #PARTY}); goods handed over credit whoever handed them ({@link #GIVER}).
     */
    public enum Share { GIVER, PARTY }

    /** What a giver's mark shows a player. */
    public enum Phase { NONE, OFFER, READY }

    public int remaining() {
        return Math.max(0, amount - done);
    }

    public boolean met() {
        return done >= amount;
    }

    public boolean stands(long day) {
        return !met() && day <= due;
    }

    public Share share() {
        return share(kind);
    }

    /** Who an ask of {@code kind} credits when met or advanced (#1847). */
    public static Share share(Kind kind) {
        return switch (kind) {
            case BOUNTY, HUNT, UNDERTAKING, CLEAR -> Share.PARTY;
            default -> Share.GIVER;
        };
    }

    /** A giver's mark from their standing asks: "?" when the player can hand one in now, "!" while any stands. */
    public static Phase phase(Collection<Ask> asks, long day, Predicate<Ask> canHandIn) {
        Phase out = Phase.NONE;
        for (Ask a : asks) {
            if (!a.stands(day)) continue;
            if (canHandIn.test(a)) return Phase.READY;
            out = Phase.OFFER;
        }
        return out;
    }
}

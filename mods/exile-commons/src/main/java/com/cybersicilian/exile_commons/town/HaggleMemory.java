package com.cybersicilian.exile_commons.town;

/**
 * What a trader remembers of haggling with one customer (#2280): whether they have talked today (tea before
 * business), whether they already named their counter today, and an offence still souring them. Days are the
 * settlement's ({@code Settlement.day}); -1 is never.
 */
public final class HaggleMemory {
    /** The last day the customer spoke with them about something other than the shop. */
    public long spokeDay = -1;
    /** The last day they countered an ask: one counter a day, then it is take it or leave it. */
    public long counteredDay = -1;
    /** Goodwill an offence took, given back on {@link #sourUntil}; 0 when nothing sours them. */
    public int sourBy;
    public long sourUntil = -1;
    /** Among a fixed-price people: no talk of prices with this customer until this day, and the ask they remember. */
    public long fixedUntil = -1;
    public int fixedAsk;

    /** Customer accounts share the keeper and character identities of the trading history. */
    public boolean helped;
    public long invited = -1, roundDay = -1;
    public int warmth, shares;
    public long hundredths;
    /** A merged fractional entitlement is due at the next funded receipt. */
    public long unfunded;

    public long funded() {
        if (hundredths < 0 || unfunded < 0 || unfunded > hundredths / 100)
            throw new IllegalArgumentException("Unbalanced shop earnings");
        return hundredths / 100 - unfunded;
    }
    public long release() {
        long paid = funded();
        hundredths -= paid * 100;
        return paid;
    }

    public boolean hasAccount() {
        return helped || warmth != 0 || shares != 0 || hundredths != 0;
    }

    /** Nothing left worth saving. */
    public boolean blank(long day) {
        return !hasAccount() && spokeDay < day && counteredDay < day && sourBy == 0 && fixedUntil <= day;
    }
}

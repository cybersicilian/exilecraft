package com.cybersicilian.exile.rules.realm.world;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;

import java.util.Comparator;

/**
 * A gift given since the last turn (#1918): coin, or goods at their worth in copper, from the house {@code from} to
 * the seat of the house {@code to}. The game has moved the coin already; the realm reads the gift the next season as
 * goodwill between the two realms ({@code step/Relate}). A gift too small for the receiver's seat to notice does
 * nothing.
 */
public record Gift(HouseId from, HouseId to, long copper) {
    /** The order a world view keeps them in. */
    public static final Comparator<Gift> ORDER = Comparator.comparing(Gift::from).thenComparing(Gift::to)
            .thenComparingLong(Gift::copper);
}

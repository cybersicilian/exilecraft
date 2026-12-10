package com.cybersicilian.exile.rules.realm.world;

import java.util.Comparator;

/**
 * What players did in an undertaking, as the realm reads it the next season (docs/exile-ai.md § Deeds, #1662). The
 * story's own deed ({@code story.Deed}) says more; only what changes the ledger comes here, and the realm steps read it
 * as they read a {@link PlayerOrder}:
 * <ul>
 *   <li>{@code SLAIN}: {@code subject} a person, who dies by the sword; their titles pass as any death's do.</li>
 *   <li>{@code RETURNED}: {@code subject} an artifact, home to the house {@code other}.</li>
 *   <li>{@code KEPT}: {@code subject} an artifact, taken from its house to the player house {@code other}, or out of
 *       every house's hands ({@link #NONE}).</li>
 *   <li>{@code LAID}: {@code subject} an artifact, laid to rest in the land {@code other}, out of every hand.</li>
 *   <li>{@code BACKED}: {@code subject} a house whose claim on the holding {@code other} gains a degree.</li>
 * </ul>
 * A deed whose subject is gone by the season it is read (the figure already dead, the claim lapsed) does nothing.
 */
public record PlayerDeed(Kind kind, int subject, int other) {
    public enum Kind { SLAIN, RETURNED, KEPT, LAID, BACKED }

    /** No other party. */
    public static final int NONE = -1;

    /** The order a world view keeps them in. */
    public static final Comparator<PlayerDeed> ORDER = Comparator.comparing(PlayerDeed::kind)
            .thenComparingInt(PlayerDeed::subject).thenComparingInt(PlayerDeed::other);

    public static PlayerDeed slain(int person) {
        return new PlayerDeed(Kind.SLAIN, person, NONE);
    }
}

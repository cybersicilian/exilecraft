package io.github.stainlessstasis.manifold.factory_component;

/**
 * Anything that can receive a payload implements this: belts, machine inputs/outputs, etc.
 */
public interface Port {
    boolean canAccept(Payload payload);
    void accept(Payload payload);
    default void acceptWithOverflow(Payload payload, double overflowAmount) {
        accept(payload);
    }

    /**
     * Accepts a payload handed over {@code ageTicks} ago. A measured step hands a whole step's items over at once
     * (docs/simulation-engine.md, "Performance"); a lane places each where it would be by now, so a batch spreads
     * along the belt instead of jamming its entry. Anything without positions ignores the age.
     */
    default void acceptAged(Payload payload, double overflowAmount, int ageTicks) {
        acceptWithOverflow(payload, overflowAmount);
    }

    /** The age of the {@code index}th of the items a step of {@code dt} ticks hands over, one a tick, oldest first. */
    static int handOverAge(int dt, int index) {
        return Math.max(dt - 1 - index, 0);
    }
}

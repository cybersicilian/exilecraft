package com.cybersicilian.exile_core.anim;

/**
 * A {@link Moves} condition that is sent only when it changes, for callers that test a state every tick (a bow drawn,
 * a gun aimed, a werewolf form). One per state; client side, like {@link Moves}.
 */
public final class HeldCondition {
    private final String path;
    private boolean on;

    /** {@code path} is "system/state", in the exile namespace. */
    public HeldCondition(String path) {
        this.path = path;
    }

    /** Holds or clears the state; true when it changed, so the caller can fire its rising or falling moment. */
    public boolean set(boolean now) {
        if (now == on) return false;
        on = now;
        Moves.condition(path, now);
        return true;
    }

    public boolean on() {
        return on;
    }
}

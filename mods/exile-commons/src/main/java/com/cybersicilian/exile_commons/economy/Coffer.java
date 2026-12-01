package com.cybersicilian.exile_commons.economy;

/** A treasury with no market: a realm's or a toll keeper's purse (docs/realms.md R2, R3). */
public final class Coffer implements Treasury {
    private long copper;

    public Coffer(long copper) {
        this.copper = Math.max(0, copper);
    }

    @Override public long treasury() {
        return copper;
    }

    @Override public void addTreasury(long amount) {
        copper = Math.max(0, copper + amount);
    }
}

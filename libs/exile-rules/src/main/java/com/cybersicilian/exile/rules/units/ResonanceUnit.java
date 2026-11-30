package com.cybersicilian.exile.rules.units;

/**
 * Resonance in each mod's own unit (docs/progression/magic-roots.md, Hold): 1 R = 1 mB of Liquid Resonance = 100
 * Botania mana = 1 Ars Source = 1 Neo Vitae LP. A vessel that stores one of these units shows a fluid face of Liquid
 * Resonance (#384); the arithmetic here is that face's, so every vessel rounds the same way.
 *
 * <p>Only whole mB cross the face. A pool holding 250 mana gives 2 mB to a pipe; the last 50 mana stays put for the
 * mod's own carriers (Botania's spreaders). So a pump looping pool to tank to pool can never make or lose Resonance.
 */
public enum ResonanceUnit {
    LIQUID(1),
    BOTANIA_MANA(100),
    ARS_SOURCE(1),
    VITAE_LP(1),
    /** Goety's soul energy (#645): a focus's or ritual's soul cost, 1 soul = 1 R, a balance number. */
    GOETY_SOUL(1);

    /** How many of this unit make 1 R (1 mB). */
    public final int perMb;

    ResonanceUnit(int perMb) {
        this.perMb = perMb;
    }

    /** Whole mB in {@code amount} of this unit, rounded down; never negative, capped at {@code Integer.MAX_VALUE}. */
    public int wholeMb(long amount) {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0, amount) / perMb);
    }

    /** Whole mB a spender pays for {@code amount} of this unit, rounded up so a cost is never free. */
    public int costMb(long amount) {
        if (amount <= 0) return 0;
        return (int) Math.min(Integer.MAX_VALUE, (amount + perMb - 1) / perMb);
    }

    /** This unit's amount in {@code mb} of Liquid Resonance. */
    public long fromMb(int mb) {
        return (long) mb * perMb;
    }

    /** mB a vessel holding {@code stored} of {@code capacity} takes out of an offer of {@code offerMb}. */
    public int fillable(long stored, long capacity, int offerMb) {
        return Math.max(0, Math.min(offerMb, wholeMb(capacity - stored)));
    }

    /** mB a vessel holding {@code stored} gives to a request for {@code wantMb}. */
    public int drainable(long stored, int wantMb) {
        return Math.max(0, Math.min(wantMb, wholeMb(stored)));
    }
}

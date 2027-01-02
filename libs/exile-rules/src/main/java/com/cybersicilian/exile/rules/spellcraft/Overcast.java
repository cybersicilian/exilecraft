package com.cybersicilian.exile.rules.spellcraft;

/** The opt-in cast must be exactly one circle beyond the caster's Channeling range. */
public final class Overcast {
    private Overcast() {}

    public static boolean admits(int channelingLevel, int circle) {
        if (channelingLevel < 1 || circle < 1 || circle > Circles.MAX) return false;
        int cap = Math.min(Circles.MAX, 1 + (channelingLevel - 1) / 12);
        return circle == cap + 1;
    }

    /** Do not clamp the shaped shot: an excessive number of raisers must fail closed. */
    public static boolean admits(int channelingLevel, Shot shot) {
        if (shot.payloads().isEmpty()) return false;
        int top = shot.payloads().stream().mapToInt(Card.Payload::circle).max().orElse(0);
        return admits(channelingLevel, (int) Math.min(Integer.MAX_VALUE, (long) top + shot.raisers()));
    }
}

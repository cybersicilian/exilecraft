package com.cybersicilian.exile_frontier.boss.dragon;

/**
 * The haul meter (docs/bosses/11-ender-dragon.md § The haul): what the cranks have wound in. Each hand on a latched
 * winch's crank adds half a point a tick (0.8 for a lone player); with one chain it stops at half the target, because
 * one chain drags the dragon low and two bring it down; a Thrash takes 25 back from a winch whose crank is held and 8
 * from one let go. Numbers only, so it is tested without a level.
 */
public final class Haul {
    public static final float PER_HAND = 0.5F, SOLO = 0.8F, HELD_LOSS = 25.0F, LOOSE_LOSS = 8.0F;
    private float value;

    /** What the meter must reach: 100, 160 for eight or more, 140 once it is Unbound. */
    public static int target(int players, int phase) {
        return phase >= 3 ? 140 : players >= 8 ? 160 : 100;
    }

    public float value() {
        return value;
    }

    public void set(float value) {
        this.value = Math.max(0.0F, value);
    }

    /** Two handles a winch: the hands on one winch's crank, a turning shaft counting as one of them and never a third. */
    public static int hands(int players, boolean driven) {
        return Math.min(2, Math.max(0, players) + (driven ? 1 : 0));
    }

    /** One tick of cranking by {@code hands} with {@code chains} latched; true once the meter is full. */
    public boolean crank(int hands, int chains, boolean solo, int target) {
        if (chains <= 0) return false;
        float cap = chains >= 2 || solo ? target : target / 2.0F;
        if (value < cap) value = Math.min(cap, value + hands * (solo ? SOLO : PER_HAND));
        return value >= target;
    }

    /** A Thrash on one latched winch. */
    public void thrash(boolean held) {
        value = Math.max(0.0F, value - (held ? HELD_LOSS : LOOSE_LOSS));
    }

    public void drop() {
        value = 0.0F;
    }
}

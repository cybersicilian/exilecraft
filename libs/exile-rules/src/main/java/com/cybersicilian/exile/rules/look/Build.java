package com.cybersicilian.exile.rules.look;

/**
 * How a species is put together (docs/characters.md, Species bodies): how many times a human's each part of the player
 * model is across ({@code x}), long ({@code y}) and deep ({@code z}). Lengths here are the model's pixels, y downward
 * with the soles at {@link #SOLES}; a build keeps about a human's height, which the species' scale then changes.
 */
public record Build(Scale head, Scale body, Scale arms, Scale legs) {
    public record Scale(float x, float y, float z) {
        public static final Scale ONE = new Scale(1, 1, 1);

        public Scale times(Scale o) { return new Scale(x * o.x, y * o.y, z * o.z); }
    }

    public static final Build HUMAN = new Build(Scale.ONE, Scale.ONE, Scale.ONE, Scale.ONE);
    public static final float SOLES = 24;
    private static final float LIMB = 12, HEAD = 8, HALF_CHEST = 4, HALF_HIPS = 1.9f, ARM_TOP = 2, ARM_INNER = 1;

    /** This build with each part's scale multiplied by {@code o}'s: a physique on a species. */
    public Build times(Build o) {
        return o.equals(HUMAN) ? this : new Build(head.times(o.head), body.times(o.body), arms.times(o.arms), legs.times(o.legs));
    }

    /** Where the legs hang from. */
    public float hips() { return SOLES - LIMB * legs.y(); }

    /** Where the head and body meet. */
    public float neck() { return hips() - LIMB * body.y(); }

    /** Where the arms hang from, below the neck. */
    public float shoulder() { return neck() + ARM_TOP * arms.y(); }

    /** How far an arm hangs from the middle, so that it lies against the chest. */
    public float shoulderSpan() { return HALF_CHEST * body.x() + ARM_INNER * arms.x(); }

    /** How far a leg hangs from the middle. */
    public float hipSpan() { return HALF_HIPS * (body.x() + legs.x()) / 2; }

    /** Soles to crown. */
    public float height() { return SOLES - neck() + HEAD * head.y(); }
}

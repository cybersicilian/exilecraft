package com.cybersicilian.exile.rules.work;

/**
 * One rung of a processing ladder (docs/progression/processing-ladders.md): how one piece of a resource is worked at
 * that rung. The hand recipe (the grid's) is the baseline every rung is measured against, so a rung's yield follows
 * whatever the grid gives, and a pack that changes the grid changes every rung with it. Pure rule, no Minecraft.
 *
 * @param id         the rung's name, as the ladder doc writes it
 * @param strokes    hand strokes (saw strokes, crank turns) that work one piece; 0 when the rung runs on its own
 * @param yieldNum   the rung's yield over the hand recipe's, as a fraction: 3/2 gives six where the grid gives four
 * @param yieldDen   see {@code yieldNum}
 * @param byproducts by-products (sawdust, slag) a piece gives besides its yield
 * @param batch      pieces the rung holds and works in one loading; 1 when it takes one at a time
 */
public record Rung(String id, int strokes, int yieldNum, int yieldDen, int byproducts, int batch) {
    public Rung {
        if (strokes < 0 || yieldNum < 1 || yieldDen < 1 || byproducts < 0 || batch < 1) {
            throw new IllegalArgumentException("bad rung " + id);
        }
    }

    /** What one piece yields here, from what the hand recipe gives: never less than the hand recipe. */
    public int yield(int handYield) {
        if (handYield <= 0) return 0;
        return Math.max(handYield, handYield * yieldNum / yieldDen);
    }

    /** Share of a piece done after {@code done} strokes, 0 to 1. */
    public double progress(int done) {
        return strokes == 0 ? 1.0 : Math.min(1.0, Math.max(0, done) / (double) strokes);
    }
}

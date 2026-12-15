package com.cybersicilian.exile.rules.work;

/**
 * The metal stock ladder's rungs below Create's press and Crafts &amp; Additions' rolling mill
 * (docs/progression/processing-ladders.md, metal stock; #2337). Each rung's yield is measured against the recipe the
 * machine above it runs for the same step: the press's for beating an ingot to a plate, the rolling mill's for drawing
 * an ingot to rods or a plate to wire. Change that recipe and every rung moves with it.
 * <ul>
 *   <li>{@link #BEATING} (Act 0): one cold ingot laid on the stone anvil, struck flat with a hammer you hold; the
 *       hammer wears.</li>
 *   <li>{@link #DRAWING} (Act 0): one ingot or plate clamped at the bench vise's draw plate and pulled through by hand,
 *       hole by hole, into rods or wire.</li>
 *   <li>{@link #FILING} (Act 1): one metal rod clamped in the bench vise's jaws, a thread filed into it with a file you
 *       hold, then cut into {@link #SCREWS_PER_ROD} screws; the file wears.</li>
 *   <li>{@link #CRANK_BENCH} (Act 1): a stack of ingots through the hand rolls into plates, or a stack of plates through
 *       the drawing die into wire, a few turns of the crank a piece; no tool wears, and a townsperson or a Create
 *       deployer can turn it.</li>
 *   <li>{@link #MACHINE_SHOP} (Act 4): a formed shop on electricity that cuts a rack of bar stock to a
 *       {@link PartsPlan} (plates, rods, wire and screws in one pass). No strokes; it runs. Its Act 7 grade cuts with
 *       a beam, from sheet and bar as well as ingots.</li>
 * </ul>
 * None adds yield over the machine's recipe: the hand and crank rungs differ by setup (a tool, a batch), and the
 * machines keep their speed and automation as the rotation rung's gain.
 */
public final class Stock {
    public static final Rung BEATING = new Rung("beating", 6, 1, 1, 0, 1);
    public static final Rung DRAWING = new Rung("drawing", 5, 1, 1, 0, 1);
    public static final Rung FILING = new Rung("filing", 4, 1, 1, 0, 1);
    public static final Rung CRANK_BENCH = new Rung("crank_drawing_bench", 3, 1, 1, 0, 64);
    public static final Rung MACHINE_SHOP = new Rung("machine_shop", 0, 1, 1, 0, 256);
    /** Screws one rod files into: no machine recipe to measure against, so the ladder sets it (Satisfactory's 1:4). */
    public static final int SCREWS_PER_ROD = 4;

    private Stock() {}
}

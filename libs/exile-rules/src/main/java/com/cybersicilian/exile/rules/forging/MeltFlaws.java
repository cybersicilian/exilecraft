package com.cybersicilian.exile.rules.forging;

import com.cybersicilian.exile.rules.knapping.PixelMask;
import java.util.SplittableRandom;

/**
 * Flaws a melt carries onto the anvil (#304). An ore smelted without dressing leaves slag in its metal ("melts carry
 * impurities from the ore... impurities show up later as flaws on the anvil"), and the slag sits in pixels of the
 * piece. A blow on a slag pixel that metal has reached works the slag out instead of thinning the metal: a hidden
 * extra target. Slag still in the finished part caps its grade, one grade per flaw below Superior. At Smithing 60 the
 * smith reads the flaws ("read a flaw in a part and work it out") and the piece waits for them before it is done.
 * <p>
 * The rule takes purity as a number from 0 to 1; where the number comes from (a component on the ingot, a bloom item,
 * or the melt in the forge) is #3040's call. {@link #CLEAN} and above forges clean, so washed or dressed ore loses
 * nothing; the purity constants below are the defaults that call is expected to stamp.
 */
public record MeltFlaws(PixelMask slag) {
    public static final MeltFlaws NONE = new MeltFlaws(PixelMask.EMPTY);
    /** Purity at or above which a melt forges without flaws. */
    public static final double CLEAN = 0.95;
    /** Purity lost per flaw below {@link #CLEAN}. */
    public static final double PER_FLAW = 0.1;
    /** The most flaws one piece carries. */
    public static final int MAX_FLAWS = 3;
    /** The Smithing level that reads a flaw ({@code skills/smithing.json}, level 60). */
    public static final int READ_LEVEL = 60;
    /** Raw ore smelted straight in a furnace: two flaws. */
    public static final double RAW_SMELTED = 0.8;
    /** Crushed ore washed (Create) or otherwise dressed: clean. */
    public static final double WASHED = 1.0;

    /** How many flaws a melt of this purity leaves in a piece. */
    public static int count(double purity) {
        if (purity >= CLEAN) {
            return 0;
        }
        return Math.min(MAX_FLAWS, (int) Math.ceil((CLEAN - Math.max(0.0, purity)) / PER_FLAW - 1e-9));
    }

    /**
     * The flaws laid in a piece: {@link #count} pixels of it, never the lump's root, picked by {@code seed} so the
     * same piece always shows the same flaws (a save, a reload, the client and the server agree).
     */
    public static MeltFlaws lay(DrawGrid.Work w, double purity, long seed) {
        int n = count(purity);
        PixelMask open = w.piece().without(w.rootX(), w.rootY());
        int[] cells = new int[open.count()];
        int k = 0;
        for (int i = 0; i < PixelMask.SIZE * PixelMask.SIZE; i++) {
            if (open.has(i % PixelMask.SIZE, i / PixelMask.SIZE)) {
                cells[k++] = i;
            }
        }
        SplittableRandom rng = new SplittableRandom(seed);
        PixelMask slag = PixelMask.EMPTY;
        for (int j = 0; j < Math.min(n, cells.length); j++) {
            int pick = j + rng.nextInt(cells.length - j);
            int c = cells[pick];
            cells[pick] = cells[j];
            slag = slag.with(c % PixelMask.SIZE, c / PixelMask.SIZE);
        }
        return new MeltFlaws(slag);
    }

    /** The piece with one blow more to its fewest per flaw, so working them out costs no grade. */
    public DrawGrid.Work price(DrawGrid.Work w) {
        return new DrawGrid.Work(w.piece(), w.root(), w.metal(), w.thin(), w.burrs(), w.cracked(), w.reserve(),
                w.blows(), w.minBlows() + slag.count());
    }

    /** Whether a smith of this Smithing level reads the flaws. */
    public static boolean readable(int smithingLevel) {
        return smithingLevel >= READ_LEVEL;
    }

    /** The flaws shown to a smith of this level: all of them at Smithing 60, none below. */
    public PixelMask shown(int smithingLevel) {
        return readable(smithingLevel) ? slag : PixelMask.EMPTY;
    }

    /** Slag still in the part: in a pixel metal holds (slag in a pixel cracked off or never reached goes with it). */
    public PixelMask left(DrawGrid.Work w) {
        return slag.and(w.metal());
    }

    /** One blow and what it did: {@code worked} when it worked a flaw out rather than going to the grid. */
    public record Struck(boolean worked, MeltFlaws flaws, DrawGrid.Blow blow) {
    }

    /**
     * A blow on pixel (x, y). On a slag pixel metal holds, at working heat, it works the flaw out: it counts as a blow
     * and leaves the metal as it was. Anywhere else it is {@link DrawGrid#blow}.
     */
    public Struck blow(DrawGrid.Work w, int x, int y, DrawGrid.Temp temp) {
        boolean onSlag = PixelMask.inGrid(x, y) && left(w).has(x, y);
        if (!onSlag || temp == DrawGrid.Temp.TOO_COLD) {
            return new Struck(false, this, DrawGrid.blow(w, x, y, temp));
        }
        int blows = w.blows() + (temp == DrawGrid.Temp.WORK_HARDENING ? 2 : 1);
        DrawGrid.Work struck = w.with(w.metal(), w.thin(), w.burrs(), w.cracked(), w.reserve(), blows);
        return new Struck(true, new MeltFlaws(slag.without(x, y)), new DrawGrid.Blow(DrawGrid.Mark.DREW, struck));
    }

    /**
     * Whether the piece is finished: the grid's own end, and for a smith who reads flaws, no flaw left to work out
     * (a smith who cannot see them finishes as before, slag and all).
     */
    public boolean done(DrawGrid.Work w, int smithingLevel) {
        return w.done() && (!readable(smithingLevel) || left(w).isEmpty());
    }

    /** The best blow: a flaw left, for a smith who reads it, else {@link DrawGrid#bestBlow}; null when done. */
    public int[] bestBlow(DrawGrid.Work w, int smithingLevel) {
        PixelMask left = shown(smithingLevel).and(w.metal());
        for (int i = 0; i < PixelMask.SIZE * PixelMask.SIZE; i++) {
            if (left.has(i % PixelMask.SIZE, i / PixelMask.SIZE)) {
                return new int[]{i % PixelMask.SIZE, i / PixelMask.SIZE};
            }
        }
        return DrawGrid.bestBlow(w);
    }

    /** The cap the slag left in the part puts on its grade: none clean, then Fine, Plain, Rough. */
    public ForgeQuality cap(DrawGrid.Work w) {
        int n = left(w).count();
        return n == 0 ? ForgeQuality.MASTERWORK
                : ForgeQuality.values()[Math.max(0, ForgeQuality.SUPERIOR.ordinal() - n)];
    }

    /** {@link DrawGrid#grade} capped by the slag left; a masterwork needs every flaw worked out. */
    public ForgeQuality grade(DrawGrid.Work w, double skillGrades, ForgeQuality anvilCap, boolean masterwork) {
        boolean clean = left(w).isEmpty();
        return ForgeQuality.min(DrawGrid.grade(w, skillGrades, anvilCap, masterwork && clean), cap(w));
    }
}

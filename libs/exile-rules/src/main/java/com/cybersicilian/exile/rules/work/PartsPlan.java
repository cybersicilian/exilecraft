package com.cybersicilian.exile.rules.work;

/**
 * A machine shop's parts plan (#2337, docs/progression/processing-ladders.md, metal stock): the bill of parts one pass
 * of bar stock is cut to. The share is in pieces of stock: a pass of eight ingots on the plan {@link #KIT} gives two as
 * plates, two as rods, two as wire and two as screws. What each piece gives of a part comes from the machines' own
 * recipes (the press, the rolling mill) and the filing rung, so the plan only decides the share.
 * <p>
 * The shop's cutters start from ingots. At its laser grade (Act 7) the beam cuts from sheet and bar too, and
 * {@link #reach} says what a plate or a rod on the bed can still be cut to: a plate to wire, a rod to screws, and
 * anything else on the bill stays the stock it was, never lost. Pure rule, no Minecraft.
 */
public enum PartsPlan {
    /** Everything as plates. */
    PLATES(1, 0, 0, 0),
    /** Everything as rods. */
    RODS(0, 1, 0, 0),
    /** Everything as wire: pressed, then drawn. */
    WIRE(0, 0, 1, 0),
    /** Everything as screws: rolled to rod, then threaded and cut. */
    SCREWS(0, 0, 0, 1),
    /** A kit: a quarter each of plates, rods, wire and screws; what's left over stays plates. */
    KIT(1, 1, 1, 1);

    /** What a share is cut into. */
    public enum Part { PLATE, ROD, WIRE, SCREW }

    /** What lies on the bed. */
    public enum Bar { INGOT, PLATE, ROD }

    private final int[] weights;

    PartsPlan(int plates, int rods, int wire, int screws) {
        this.weights = new int[] {plates, rods, wire, screws};
    }

    /** The plan for a panel option, wrapping round. */
    public static PartsPlan of(int option) {
        return values()[Math.floorMod(option, values().length)];
    }

    /**
     * Shares {@code pieces} of stock among the parts, indexed by {@link Part#ordinal()}: each its weight's part, rounded
     * down, and the remainder to the first part the plan cuts at all.
     */
    public int[] split(int pieces) {
        int[] out = new int[weights.length];
        if (pieces <= 0) return out;
        int sum = 0;
        for (int w : weights) sum += w;
        int given = 0;
        for (int i = 0; i < weights.length; i++) {
            out[i] = pieces * weights[i] / sum;
            given += out[i];
        }
        for (int i = 0; i < weights.length; i++) {
            if (weights[i] > 0) {
                out[i] += pieces - given;
                break;
            }
        }
        return out;
    }

    /** Whether the plan cuts {@code p} at all. */
    public boolean cuts(Part p) {
        return weights[p.ordinal()] > 0;
    }

    /**
     * What a piece of {@code from} is cut to when the bill asks for {@code want}: an ingot to anything; a plate to wire,
     * else it stays a plate; a rod to screws, else it stays a rod.
     */
    public static Part reach(Bar from, Part want) {
        return switch (from) {
            case INGOT -> want;
            case PLATE -> want == Part.WIRE ? Part.WIRE : Part.PLATE;
            case ROD -> want == Part.SCREW ? Part.SCREW : Part.ROD;
        };
    }

    /** Whether the plan asks a piece of {@code from} for any work: false when every share would stay the stock it was. */
    public boolean works(Bar from) {
        for (Part p : Part.values()) {
            if (!cuts(p)) continue;
            Part got = reach(from, p);
            if (from == Bar.INGOT || (from == Bar.PLATE && got != Part.PLATE) || (from == Bar.ROD && got != Part.ROD)) return true;
        }
        return false;
    }
}

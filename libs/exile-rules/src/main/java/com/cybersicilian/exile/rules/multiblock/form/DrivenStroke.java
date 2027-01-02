package com.cybersicilian.exile.rules.multiblock.form;

/**
 * One mechanical stroke, measured only while coupled and driven. A partial stroke
 * may finish with fewer heads. Extra heads must wait for a complete new stroke.
 * Fixed point keeps a steady period exact without accumulating floating point error.
 */
public record DrivenStroke(long angle, int heads) {
    public static final long TURN = 1L << 48;
    public static final DrivenStroke REST = new DrivenStroke(0,0);

    public DrivenStroke {
        if (heads < 0 || angle < 0 || angle > TURN || heads == 0 || angle == 0) {
            heads = 0;
            angle = 0;
        }
    }

    public int couple(int demand) {
        return Math.max(0,heads==0 ? demand : Math.min(heads,demand));
    }

    public DrivenStroke powered(int demand, int period) {
        int active = couple(demand);
        if (period <= 0 || active == 0 || complete()) return this;
        long step = Math.ceilDiv(TURN,(long)period);
        return new DrivenStroke(Math.min(TURN,angle+step),active);
    }

    public boolean complete() { return angle == TURN; }
    public float fraction() { return (float)angle/TURN; }
}

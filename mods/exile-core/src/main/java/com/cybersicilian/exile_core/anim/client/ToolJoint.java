package com.cybersicilian.exile_core.anim.client;

import com.cybersicilian.exile_core.anim.WorkBeat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/** Coordinates in the source sprite, origin at top left. Each leaf is rigid around the common pin. */
enum ToolJoint implements ToolRig {
    BELLOWS(3.5f, 12.5f, 8),
    TONGS(9, 6, 10),
    SHEARS(4.5f, 11.5f, 6),
    CUTTERS(10, 5, 8);

    enum Leaf {
        SPINDLE(0, 0), BACK(0, 0), MOVING(0, 0), LIP(0, 0), PIN(0, 0), UPPER(-1, .035f), LOWER(1, -.035f),
        PLEAT_A(-.65f, -.08f), PLEAT_B(-.32f, -.1f), RIDGE(0, -.06f),
        PLEAT_C(.32f, -.12f), PLEAT_D(.65f, -.14f);

        final float turn, depth;

        Leaf(float turn, float depth) {
            this.turn = turn;
            this.depth = depth;
        }
    }

    final float x, y, travel;

    ToolJoint(float x, float y, float travel) {
        this.x = x;
        this.y = y;
        this.travel = travel;
    }

    // Inclusive bounds of the leather on each row. The two boards carry their handles with them.
    private static final int[] LEFT =  {16,16,16, 8, 7, 7, 6, 5, 5, 5, 5};
    private static final int[] RIGHT = {-1,-1,-1, 8,12,12,12,12,10, 9, 6};

    @Override
    public void move(PoseStack pose, Leaf leaf, float angle) {
        float px = x / 16, py = 1 - y / 16;
        pose.translate(px, py, leaf.depth * Math.abs(angle) / (16 * travel));
        pose.mulPose(Axis.ZP.rotationDegrees(leaf.turn * angle));
        pose.translate(-px, -py, 0);
    }

    @Override
    public Leaf leaf(int col, int row, String layer) {
        int diagonal = col + row;
        if (this == BELLOWS) {
            if (row >= 11 && col <= 5) return Leaf.PIN;
            if (row <= 3) return Leaf.UPPER;
            if (row < LEFT.length && col >= LEFT[row] && col <= RIGHT[row]) {
                return switch (diagonal) {
                    case 11, 12, 13 -> Leaf.PLEAT_A;
                    case 14 -> Leaf.PLEAT_B;
                    case 15 -> Leaf.RIDGE;
                    case 16 -> Leaf.PLEAT_C;
                    default -> Leaf.PLEAT_D;
                };
            }
            return diagonal < 15 ? Leaf.UPPER : Leaf.LOWER;
        }
        if (this == SHEARS) {
            // The spring stays seated at the heel. Both blades run forward from it.
            if ((row >= 11 && col <= 5) || (row == 10 && col <= 6)) return Leaf.PIN;
            return diagonal <= 14 ? Leaf.UPPER : Leaf.LOWER;
        }
        if (this == CUTTERS && layer.contains("/pivot")) return Leaf.PIN;
        if (this == TONGS && col >= 8 && col <= 9 && row >= 5 && row <= 6) return Leaf.PIN;
        // Crossed levers: each jaw belongs to the handle on the opposite side of the centre line.
        boolean jaw = this == CUTTERS ? layer.contains("/jaws") : col - row > x - y;
        return (diagonal < 15) == jaw ? Leaf.UPPER : Leaf.LOWER;
    }

    private static float ramp(float t, float start, float end) {
        float f = Math.max(0, Math.min(1, (t - start) / (end - start)));
        return f * f * (3 - 2 * f);
    }

    float angle(WorkBeat verb, float t) {
        // The cutter art starts shut. Open before each cut, then meet on the shear clip's two accents.
        if (this == CUTTERS) return -travel * (ramp(t, 0, .24f) - ramp(t, .24f, .4f)
                + ramp(t, .4f, .55f) - ramp(t, .55f, .7f));
        float closed = switch (verb) {
            case PUMP -> ramp(t, .25f, .5625f) - ramp(t, .5625f, 1);
            case SHEAR -> ramp(t, .12f, .4f) - ramp(t, .4f, .55f)
                    + ramp(t, .55f, .7f) - ramp(t, .7f, 1);
            case QUENCH -> ramp(t, 0, .25f) - ramp(t, .85f, 1);
            default -> ramp(t, 0, 1f / 3) - ramp(t, .65f, 1);
        };
        return travel * closed;
    }
}

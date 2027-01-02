package com.cybersicilian.exile_core.anim.client;

import com.cybersicilian.exile_core.anim.client.ToolJoint.Leaf;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/** Coordinates and travel are in sprite pixels. Moving sections can uncover a recessed surface. */
enum ToolMechanism implements ToolRig {
    MORTAR(8, 8.7f), LOAD(8, 8.7f), SKETCH(7, 9), ASSAY(5, 11), DRILL(8, 7),
    STRIKER(6, 9), COMPASS(7.5f, 9.5f), SEXTANT(8, 3), THEODOLITE(8, 4),
    CUTTER(6.5f, 6.5f), ROLLER(7.5f, 7.5f);

    private final float x, y;

    ToolMechanism(float x, float y) {
        this.x = x;
        this.y = y;
    }

    private static final int[] PESTLE_START = {10,9,8,8,8,8,7,7,6,7};
    private static final int[] PESTLE_END = {11,12,12,11,10,10,10,9,9,8};
    private static final int[] QUILL_START = {11,10,9,8,8,8,8,7,6};
    private static final int[] QUILL_END = {13,13,13,12,12,11,11,10,7};

    @Override
    public Leaf leaf(int col, int row, String layer) {
        if (this == LOAD) return MORTAR.leaf(col, row, layer);
        if (this == MORTAR && row >= 10) return Leaf.LIP;
        if (this == CUTTER) {
            if (col == 6 && row == 6) return Leaf.PIN;
            return (col < row) == (col + row < 12) ? Leaf.UPPER : Leaf.LOWER;
        }
        boolean moving = switch (this) {
            case MORTAR -> col >= PESTLE_START[row] && col <= PESTLE_END[row];
            case SKETCH -> row < QUILL_START.length && col >= QUILL_START[row] && col <= QUILL_END[row];
            case ASSAY -> row >= 4 && row <= 12 && (row < 8 ? col >= 4 && col <= 5 : col >= 3 && col <= 6);
            case DRILL -> row <= 10;
            case STRIKER -> col < 8 && row <= 10 && (row < 8 || col + row < 16);
            case COMPASS -> switch (row) {
                case 7 -> col == 8 || col == 9;
                case 8 -> col == 8;
                case 9 -> col >= 6 && col <= 8;
                case 10 -> col == 6 || col == 7;
                case 11 -> col == 6;
                default -> false;
            };
            case SEXTANT -> (col == 7 || col == 8) && row >= 4 && row <= 13;
            case THEODOLITE -> row <= 3;
            case LOAD, ROLLER, CUTTER -> false;
        };
        return moving ? Leaf.MOVING : Leaf.PIN;
    }

    // Sample a neighbouring texel from the same atlas entry for the surface behind a moving piece.
    @Override
    public int backing(int col, int row, Leaf leaf) {
        if (leaf != Leaf.MOVING) return -1;
        return switch (this) {
            case MORTAR, LOAD -> switch (row) {
                case 4 -> pixel(6, 4);
                case 5, 6 -> pixel(6, row);
                case 7, 8 -> pixel(5, row);
                case 9 -> pixel(6, 9);
                default -> -1;
            };
            case SKETCH -> row < 4 ? -1 : pixel(row == 4 ? 7 : 6, row == 8 ? 7 : row);
            case ASSAY -> pixel(row < 7 ? 6 : 7, row);
            case COMPASS -> pixel(10, 9);
            case SEXTANT -> row <= 8 || row >= 12 ? pixel(6, row) : -1;
            case THEODOLITE -> row == 3 && col >= 6 && col <= 9 ? pixel(6, 4) : -1;
            default -> -1;
        };
    }

    private static int pixel(int x, int y) {
        return y * 16 + x;
    }

    record Travel(float dx, float dy, float degrees) {}
    private static final Travel REST = new Travel(0, 0, 0);

    Travel travel(float t) {
        if (this == COMPASS || this == SEXTANT || this == THEODOLITE) return new Travel(0, 0, t);
        if (this == DRILL) return new Travel(1.75f * t, 0, 0);
        if (t <= 0 || t >= 1) return REST;
        float press = (float) Math.pow(Math.sin(Math.PI * t), 2);
        float pass = press * (float) Math.sin(4 * Math.PI * t);
        float lift = press * (float) Math.cos(4 * Math.PI * t);
        return switch (this) {
            case MORTAR -> new Travel(1.55f * pass, .48f * lift, 14 * pass + 9 * press);
            case LOAD -> new Travel(1.2f * press, 2.1f * press, -12 * press);
            case SKETCH -> new Travel(1.6f * pass, .45f * lift, 11 * pass);
            case ASSAY -> new Travel(1.45f * press, 2.2f * press, -28 * press);
            case STRIKER -> new Travel(2.3f * press, -1.25f * press, 14 * pass);
            case CUTTER -> new Travel(0, 0, ToolJoint.CUTTERS.angle(WorkBeat.SHEAR, t));
            case ROLLER -> new Travel(2.25f * pass, 0, (float) Math.toDegrees(1.5 * pass));
            default -> REST;
        };
    }

    @Override
    public void move(PoseStack pose, Leaf leaf, float phase) {
        if (leaf == Leaf.PIN) return;
        if (leaf == Leaf.SPINDLE) {
            // The string unwinds as the bow reverses. Keep the rotating corners behind the string.
            pose.translate(.5f, 0, .5f);
            float radius = .35f;
            pose.mulPose(Axis.YP.rotation(travel(phase).dx / radius));
            pose.scale(2 * radius, 1, 2 * radius);
            pose.translate(-.5f, 0, -.5f);
            return;
        }
        if (leaf == Leaf.BACK || leaf == Leaf.LIP) {
            // Keep the recess behind the tool and the front rim over it from either face.
            pose.translate(0, 0, .5f);
            pose.scale(1, 1, leaf == Leaf.BACK ? .78f : 1.16f);
            pose.translate(0, 0, -.5f);
            return;
        }
        Travel travel = travel(phase);
        float px = x / 16, py = 1 - y / 16;
        pose.translate(px + travel.dx / 16, py + travel.dy / 16, .5f + leaf.depth / 16);
        pose.scale(1, 1, 1.06f);
        float angle = this == CUTTER ? leaf.turn * travel.degrees : travel.degrees;
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        pose.translate(-px, -py, -.5f);
    }
}

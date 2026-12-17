package com.cybersicilian.exile_legends.reeve;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;

/**
 * Which cell of a notice board a block is: the whole of a small one, or one of the nine of a board three wide and three
 * high. {@code right} counts along the board as its reader sees it, {@code up} from the ground. The foot
 * ({@link #BOTTOM}, the middle of the bottom row) keeps the board's block entity; a small board is its own foot.
 */
public enum BoardPart implements StringRepresentable {
    SINGLE("single", 0, 0),
    BOTTOM_LEFT("bottom_left", -1, 0), BOTTOM("bottom", 0, 0), BOTTOM_RIGHT("bottom_right", 1, 0),
    LEFT("left", -1, 1), MIDDLE("middle", 0, 1), RIGHT("right", 1, 1),
    TOP_LEFT("top_left", -1, 2), TOP("top", 0, 2), TOP_RIGHT("top_right", 1, 2);

    private final String name;
    final int right, up;

    BoardPart(String name, int right, int up) {
        this.name = name;
        this.right = right;
        this.up = up;
    }

    /** Whether this cell keeps the board's block entity. */
    public boolean foot() {
        return this == SINGLE || this == BOTTOM;
    }

    public boolean big() {
        return this != SINGLE;
    }

    /** This cell of a board whose foot is at {@code foot} and which faces {@code facing} (its reader's right is the facing's left hand). */
    BlockPos at(BlockPos foot, Direction facing) {
        return foot.relative(facing.getCounterClockWise(), right).above(up);
    }

    /** The foot of the board this cell at {@code pos} belongs to. */
    public BlockPos foot(BlockPos pos, Direction facing) {
        return pos.relative(facing.getCounterClockWise(), -right).below(up);
    }

    /** The cell across the board's middle, for a mirrored structure. */
    BoardPart mirrored() {
        for (BoardPart p : values()) if (big() && p.big() && p.right == -right && p.up == up) return p;
        return this;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}

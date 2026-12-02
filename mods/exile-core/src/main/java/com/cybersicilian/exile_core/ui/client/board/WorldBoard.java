package com.cybersicilian.exile_core.ui.client.board;

import com.cybersicilian.exile.rules.board.BoardGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A board that stands in the world on the block it belongs to, for choosing one of many things without a screen: you
 * look at a place and use it ({@link WorldBoards} stands it up, aims and draws it). A subclass says what hangs on it
 * and what a pick does. Pictures and figures only; the one line of words is the name of what you point at, written on
 * the board itself (docs/feedback.md).
 */
public abstract class WorldBoard {
    /** The board's side in its own pixels, and how many of them make a block (tools/gui/world_boards.py). */
    public static final int SIDE = 72;
    public static final float PX = 1f / SIDE;
    public static final BoardGrid GRID = new BoardGrid(6, 5, 3, 14, 11);

    /** What a board is made of: where its face is on the sheet, and the colours written on it. */
    public enum Look {
        /** A wooden rack of parchment cards, its name plate inked. */
        RACK(0, 0xFF3A2A1C, 0xFF2B1C12, true),
        /** A slate, chalked. */
        TALLY(80, 0xFFE6E2D6, 0xFFE6E2D6, false);

        final int v, ink, figure;
        final boolean cards;

        Look(int v, int ink, int figure, boolean cards) {
            this.v = v;
            this.ink = ink;
            this.figure = figure;
            this.cards = cards;
        }
    }

    private final BlockPos pos;
    final Look look;

    protected WorldBoard(BlockPos pos, Look look) {
        this.pos = pos.immutable();
        this.look = look;
    }

    /** The block it stands on. */
    public final BlockPos pos() { return pos; }

    /** How many things are on it, over all its rows. */
    protected abstract int size();

    protected abstract ItemStack item(int i);

    /** Whether it can be had now; the rest hang in shade. */
    protected abstract boolean lit(int i);

    /** The number by a picture, or empty for none. */
    protected abstract String figure(int i);

    /** Written on the board while place {@code i} is pointed at. */
    protected Component name(int i) { return item(i).getHoverName(); }

    /** Drawn along the board's head while nothing is pointed at. */
    protected void head(BoardPainter p) {}

    /** The thing pointed at changed; -1 for none. */
    protected void pointed(int i) {}

    /** Thing {@code i} was used ({@code many}: sneaking). Returns whether the board stays up. */
    protected abstract boolean pick(int i, boolean many);

    /** Whether the board has done its job and should fold away. */
    protected boolean done(Level level) { return false; }

    /** How far past the block's middle it stands, away from you, in blocks. */
    protected float behind() { return 0; }

    /** Whether it stands on two legs above the block rather than straight on it. */
    protected boolean legs() { return false; }

    protected SoundEvent pickSound() { return SoundEvents.CHISELED_BOOKSHELF_PICKUP; }
}

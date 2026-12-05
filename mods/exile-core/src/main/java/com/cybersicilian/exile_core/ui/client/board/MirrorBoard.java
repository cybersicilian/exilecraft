package com.cybersicilian.exile_core.ui.client.board;

import com.cybersicilian.exile_core.ui.board.BoardPayloads;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/** Someone else's board, as the server passed it on: the same pictures, shade and figures; nothing to pick. */
final class MirrorBoard extends WorldBoard {
    private final List<BoardPayloads.Entry> entries;
    private final float behind;
    private final boolean legs;

    MirrorBoard(BoardPayloads.Face face) {
        super(face.pos(), Look.values()[Math.floorMod(face.look(), Look.values().length)]);
        this.entries = face.entries();
        this.behind = face.behind();
        this.legs = face.legs();
    }

    @Override
    protected int size() { return entries.size(); }

    @Override
    protected ItemStack item(int i) { return entries.get(i).item(); }

    @Override
    protected boolean lit(int i) { return entries.get(i).lit(); }

    @Override
    protected String figure(int i) { return entries.get(i).figure(); }

    @Override
    protected boolean pick(int i, boolean many) { return true; }

    @Override
    protected float behind() { return behind; }

    @Override
    protected boolean legs() { return legs; }
}

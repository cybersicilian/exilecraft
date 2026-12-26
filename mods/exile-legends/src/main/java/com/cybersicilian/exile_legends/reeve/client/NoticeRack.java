package com.cybersicilian.exile_legends.reeve.client;

import com.cybersicilian.exile_core.ui.client.board.WorldBoard;
import com.cybersicilian.exile_core.ui.client.board.WorldBoards;
import com.cybersicilian.exile_legends.reeve.NoticePayloads;
import com.cybersicilian.exile_legends.reeve.NoticePayloads.Row;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The town's asks pinned on its notice board (#2146): a card per ask, the goods' picture and how many are still wanted,
 * lit while you carry some; the watch's wanted notices after them. Pointing at a card writes the ask on the board. Use
 * a card to take the ask on. A shipment or building sale uses normal use, with sneak-use reserved for review.
 * The census board hangs on the same rack (folk/CensusBoard): its cards carry no ask id, so they are read, not taken.
 */
final class NoticeRack extends WorldBoard {
    private List<Row> rows;
    /** Picks sent whose fresh board has not come back. */
    private int awaited;

    NoticeRack(NoticePayloads.View view) {
        super(view.pos(), Look.RACK);
        this.rows = view.rows();
    }

    /** The board after a pick, shown in place. False when none was awaited: the board was used again. */
    boolean refresh(NoticePayloads.View next) {
        if (awaited == 0) return false;
        awaited--;
        rows = next.rows();
        WorldBoards.changed(this);
        return true;
    }

    @Override
    protected int size() { return rows.size(); }

    @Override
    protected ItemStack item(int i) { return rows.get(i).icon(); }

    @Override
    protected boolean lit(int i) { return rows.get(i).ready(); }

    @Override
    protected String figure(int i) {
        int n = rows.get(i).remaining();
        return n > 0 ? String.valueOf(n) : "";
    }

    @Override
    protected Component name(int i) { return rows.get(i).line(); }

    @Override
    protected boolean pick(int i, boolean many) {
        Row row = rows.get(i);
        if (row.id().isEmpty()) return true; // a wanted notice: read, not taken
        awaited++;
        PacketDistributor.sendToServer(new NoticePayloads.Pick(pos(), row.id(),
                NoticePayloads.transfer(row.id(), row.ready(), many, many)));
        return true;
    }
}

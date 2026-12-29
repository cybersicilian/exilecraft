package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.storage.StockpilePayloads;
import com.cybersicilian.exile_core.ui.client.board.BoardPainter;
import com.cybersicilian.exile_core.ui.client.board.WorldBoard;
import com.cybersicilian.exile_core.ui.client.board.WorldBoards;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The stockpile's whole tally, stood up on its corner post: a chalked picture and count of every kind in it, most
 * first. Use a picture to lift one off the pile (sneaking, a stack); kinds buried under others are in shade and stay
 * put. Along its head: a chalk box as full as the stockpile is, and how high it stands of how high it may.
 */
final class TallyBoard extends WorldBoard implements WorldBoard.ReaderPanel {
    private static final int BOX_W = 25, CHALK = 0xFFE6E2D6;

    private StockpilePayloads.View view;
    private DimensionPanel panel;
    /** Takes sent whose fresh tally has not come back. */
    private int awaited;

    TallyBoard(StockpilePayloads.View view) {
        super(view.pos(), Look.TALLY);
        this.view = view;
        panel = new DimensionPanel(view.dimensions());
    }

    /** The tally after a take, shown in place. False when none was awaited: the post was used again. */
    boolean refresh(StockpilePayloads.View next) {
        if (awaited == 0) return false;
        awaited--;
        if (!view.dimensions().equals(next.dimensions())) panel = new DimensionPanel(next.dimensions());
        view = next;
        WorldBoards.changed(this);
        return true;
    }

    @Override
    protected int size() { return view.entries().size(); }

    @Override
    protected ItemStack item(int i) { return view.entries().get(i).item(); }

    @Override
    protected boolean lit(int i) { return view.entries().get(i).onTop(); }

    @Override
    protected String figure(int i) { return String.valueOf(view.entries().get(i).count()); }

    @Override
    public void drawPanel(BoardPainter p, float x) { panel.draw(p, x); }

    @Override
    protected void head(BoardPainter p) {
        p.piece(5, 5, 0.3f, BOX_W, 7, 84, 50);
        int fill = view.capacity() <= 0 || view.used() <= 0 ? 0
                : Math.max(1, Math.min(BOX_W - 2, Math.round((BOX_W - 2f) * view.used() / view.capacity())));
        if (fill > 0) p.piece(6, 6, 0.3f, fill, 5, 84, 40);
        p.piece(53, 5, 0.3f, 3, 7, 84, 58);
        p.text(Component.literal(view.used() + "/" + view.capacity()), 31, 5.5f, 0.4f, 20, 6, 0, CHALK);
        p.text(Component.literal(view.dimensions().height() + "/" + view.dimensions().cap()), 57, 5.5f, 0.4f, 11, 6, 0, CHALK);
    }

    @Override
    protected boolean pick(int i, boolean many) {
        StockpilePayloads.Entry e = view.entries().get(i);
        if (e.onTop()) {
            awaited++;
            PacketDistributor.sendToServer(new StockpilePayloads.Take(pos(), e.item(), many));
        }
        return true;
    }

    @Override
    protected SoundEvent pickSound() { return SoundEvents.CALCITE_HIT; }
}

package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.storage.BoxTray;
import com.cybersicilian.exile_core.ui.client.board.BoardPainter;
import com.cybersicilian.exile_core.ui.client.board.WorldBoard;
import com.cybersicilian.exile_core.ui.client.board.WorldBoards;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A basket's, sack's or crate's tray ({@link BoxTray}): what it holds, a picture and count per stack, stood over it.
 * Use a picture to take one (sneaking, the stack); along its head, how many of its places are in use. It folds away
 * once the box is empty.
 */
public final class TrayBoard extends WorldBoard {
    private static final int INK = 0xFF3A2A1C;

    private BoxTray.View view;

    private TrayBoard(BoxTray.View view) {
        super(view.pos(), Look.RACK);
        this.view = view;
    }

    /** Stands the tray up on an empty-hand use, or rechalks the one standing after a put or a take. */
    public static void accept(BoxTray.View msg) {
        if (WorldBoards.at(msg.pos()) instanceof TrayBoard open) {
            open.view = msg;
            WorldBoards.changed(open);
        } else if (msg.show() && !msg.entries().isEmpty()) {
            WorldBoards.open(new TrayBoard(msg));
        }
    }

    @Override
    protected int size() { return view.entries().size(); }

    @Override
    protected ItemStack item(int i) { return view.entries().get(i).item(); }

    @Override
    protected boolean lit(int i) { return true; }

    @Override
    protected String figure(int i) {
        int n = view.entries().get(i).item().getCount();
        return n > 1 ? String.valueOf(n) : "";
    }

    @Override
    protected void head(BoardPainter p) {
        p.text(Component.literal(view.entries().size() + "/" + view.open()), 5, 5.5f, 0.4f, 20, 6, 0, INK);
    }

    @Override
    protected boolean pick(int i, boolean many) {
        PacketDistributor.sendToServer(new BoxTray.Take(pos(), view.entries().get(i).slot(), many));
        return true;
    }

    @Override
    protected boolean done(Level level) { return view.entries().isEmpty(); }

    @Override
    protected SoundEvent pickSound() { return SoundEvents.BUNDLE_REMOVE_ONE; }
}

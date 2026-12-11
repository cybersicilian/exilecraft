package com.cybersicilian.exile_genomics.library.client;

import com.cybersicilian.exile_core.holder.HolderLines;
import com.cybersicilian.exile_core.ui.client.board.BoardPainter;
import com.cybersicilian.exile_core.ui.client.board.WorldBoard;
import com.cybersicilian.exile_core.ui.client.board.WorldBoards;
import com.cybersicilian.exile_genomics.SeedLines;
import com.cybersicilian.exile_genomics.library.LibraryPayloads;
import com.cybersicilian.exile_genomics.library.SeedLibraryEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The seed library's board (#2684): a card per line, its seed's picture and how many are kept. Pointing at a card
 * writes its name, and with a Breeder's Loupe carried what its genes show ({@link SeedLines#note}), so look-alike lines
 * read apart and the plate's search finds a line by a gene ("bountiful"). Use a card to take a seed packet of the line,
 * sneak-use it for one loose stack. Along the head, how many of its places are in use. It folds away once the library
 * is empty.
 */
public final class SeedShelf extends WorldBoard {
    private static final int INK = 0xFF3A2A1C;

    private LibraryPayloads.View view;

    private SeedShelf(LibraryPayloads.View view) {
        super(view.pos(), Look.RACK);
        this.view = view;
    }

    /** Stands the board up on an empty-hand use, or rewrites the one standing after a put or a take. */
    public static void accept(LibraryPayloads.View msg) {
        if (WorldBoards.at(msg.pos()) instanceof SeedShelf open) {
            open.view = msg;
            WorldBoards.changed(open);
        } else if (msg.show() && !msg.lines().isEmpty()) {
            WorldBoards.open(new SeedShelf(msg));
        }
    }

    private HolderLines.Line line(int i) { return view.lines().get(i); }

    @Override
    protected int size() { return view.lines().size(); }

    @Override
    protected ItemStack item(int i) { return line(i).item(); }

    @Override
    protected boolean lit(int i) { return true; }

    @Override
    protected String figure(int i) {
        int n = line(i).count();
        return n >= 1000 ? (n / 1000) + "k" : String.valueOf(n);
    }

    @Override
    protected Component name(int i) {
        MutableComponent name = item(i).getHoverName().copy();
        Component genes = SeedLines.note(item(i));
        return genes == null ? name : name.append(" · ").append(genes);
    }

    @Override
    protected void head(BoardPainter p) {
        p.text(Component.literal(size() + "/" + SeedLibraryEntity.MAX_LINES), 5, 5.5f, 0.4f, 20, 6, 0, INK);
    }

    @Override
    protected boolean pick(int i, boolean many) {
        PacketDistributor.sendToServer(new LibraryPayloads.Take(pos(), item(i), many));
        return true;
    }

    @Override
    protected boolean done(Level level) { return view.lines().isEmpty(); }

    @Override
    protected SoundEvent pickSound() { return SoundEvents.BUNDLE_REMOVE_ONE; }
}

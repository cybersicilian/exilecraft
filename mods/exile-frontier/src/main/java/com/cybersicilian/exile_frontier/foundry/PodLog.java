package com.cybersicilian.exile_frontier.foundry;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * The Pod Log (docs/inspiration/2026-11-29-story-acts-0-10.md § The Pod Log; #3454): the Wake Hall's lectern gains
 * a page when a boss rung falls. The pages and the world flags that open them are data, the {@code entries} of the
 * Wake Hall's book ({@link WakeLogText}); the log is the Wake Log's own book with those pages after its own, so the
 * hall keeps one lectern. Written so far: the last entry, the Archon's, opened by {@code boss/archon}.
 *
 * <p>{@link #refresh} lays the book again on the lectern, where it still stands; a book a player carried off is
 * replaced by the whole log.
 */
public final class PodLog {
    private PodLog() {
    }

    /** Where the Wake Hall's lectern stands, or null before the hall is built. */
    public static @Nullable BlockPos lectern(MinecraftServer server) {
        int hall = ColdRoom.hallFloor(server);
        return hall == Integer.MIN_VALUE ? null : new BlockPos(-2, hall + 1, WakeHall.R - 2);
    }

    /** The page keys of the log as the world stands: the Wake Log's, then each entry whose flag is set. */
    public static List<String> pages(WakeLogText.Book text, java.util.function.Predicate<String> flagSet) {
        List<String> pages = new ArrayList<>(text.pages());
        for (WakeLogText.Entry e : text.entries()) {
            if (flagSet.test(e.flag())) pages.add(e.page());
        }
        return pages;
    }

    /** The log as a written book. */
    public static ItemStack book(MinecraftServer server) {
        WakeLogText.Book text = WakeLogText.INSTANCE.get(WakeLogText.WAKE_HALL);
        FoundryData town = FoundryData.get(server);
        List<Filterable<Component>> pages = new ArrayList<>();
        for (String key : pages(text, town::hasFlag)) {
            pages.add(Filterable.passThrough(Component.translatable(key)));
        }
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
                Filterable.passThrough("Wake Log"), text.author(), 0, pages, true));
        book.set(DataComponents.CUSTOM_NAME, Component.translatable(text.title()));
        return book;
    }

    /** Lays the log as it now reads on the Wake Hall's lectern; nothing if the lectern is gone. */
    public static boolean refresh(MinecraftServer server) {
        BlockPos at = lectern(server);
        ServerLevel level = server.overworld();
        if (at == null || !(level.getBlockEntity(at) instanceof LecternBlockEntity lectern)) return false;
        lectern.setBook(book(server));
        lectern.setChanged();
        LecternBlock.resetBookState(null, level, at, level.getBlockState(at), true);
        return true;
    }
}

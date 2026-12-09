package com.cybersicilian.exile_core.reading.client;

import com.cybersicilian.exile_core.mixin.reading.BookPageAccessor;
import com.cybersicilian.exile_core.reading.ReadingPerks;
import com.cybersicilian.exile_core.skills.FightSync;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.LecternScreen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Reading's Bookmark, client half (#2421): a held book opens on its bookmarked page, and closing it on a page sends that
 * page to be kept on the book ({@link ReadingPerks.Mark}). A lectern keeps its own page, as in vanilla.
 */
public final class Bookmarks {
    /** The hand the open book came from (null: not a held book we follow). Render thread only. */
    private static InteractionHand open;

    private Bookmarks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(Bookmarks::onOpen);
        NeoForge.EVENT_BUS.addListener(Bookmarks::onClose);
    }

    private static void onOpen(ScreenEvent.Init.Post e) {
        open = null;
        if (!(e.getScreen() instanceof BookViewScreen book) || book instanceof LecternScreen
                || !FightSync.clientHas(ReadingPerks.BOOKMARK)) return;
        InteractionHand hand = held();
        if (hand == null) return;
        open = hand;
        int page = ReadingPerks.bookmark(Minecraft.getInstance().player.getItemInHand(hand));
        if (page > 0) book.setPage(page);
    }

    private static void onClose(ScreenEvent.Closing e) {
        if (open == null || !(e.getScreen() instanceof BookViewScreen book) || book instanceof LecternScreen) return;
        InteractionHand hand = open;
        open = null;
        ItemStack s = Minecraft.getInstance().player.getItemInHand(hand);
        int page = ((BookPageAccessor) book).exile$page();
        if (s.is(Items.WRITTEN_BOOK) && page != ReadingPerks.bookmark(s)) {
            PacketDistributor.sendToServer(new ReadingPerks.Mark(hand == InteractionHand.OFF_HAND, page));
        }
    }

    /** The hand holding a written book (main first, as vanilla opens it), or null. */
    private static InteractionHand held() {
        var p = Minecraft.getInstance().player;
        if (p == null) return null;
        if (p.getMainHandItem().is(Items.WRITTEN_BOOK)) return InteractionHand.MAIN_HAND;
        return p.getOffhandItem().is(Items.WRITTEN_BOOK) ? InteractionHand.OFF_HAND : null;
    }
}

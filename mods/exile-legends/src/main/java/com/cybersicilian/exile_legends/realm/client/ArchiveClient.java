package com.cybersicilian.exile_legends.realm.client;

import com.cybersicilian.exile_legends.book.BookPages;
import com.cybersicilian.exile_legends.realm.ArchivePages;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Opens a volume of the Archive (#1428) in the vanilla book screen. Paragraphs are packed whole onto pages by the
 * lines the font gives them; a link in one is a click event the book screen runs, which closes the book and asks the
 * server for the volume it names.
 */
public final class ArchiveClient {
    /** Text width of a vanilla book page, in pixels. */
    private static final int PAGE_WIDTH = 114;
    private static final int MAX_PAGES = 100;

    private ArchiveClient() {}

    public static void open(ArchivePages msg) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        List<Component> pages = new ArrayList<>();
        MutableComponent page = Component.empty();
        int used = 0;
        for (Component block : msg.blocks()) {
            boolean turn = block.getString().equals(ArchivePages.BREAK);
            int lines = turn ? 0 : Math.max(1, font.split(block, PAGE_WIDTH).size());
            if (used > 0 && (turn || used + lines > BookPages.LINES_PER_PAGE)) {
                pages.add(page);
                page = Component.empty();
                used = 0;
            }
            if (turn || pages.size() >= MAX_PAGES) continue;
            if (used > 0) page.append("\n");
            page.append(block);
            used += lines;
        }
        if (used > 0 && pages.size() < MAX_PAGES) pages.add(page);
        if (pages.isEmpty()) pages.add(Component.translatable("exile_legends.archive.bare"));
        mc.setScreen(new BookViewScreen(new BookViewScreen.BookAccess(pages)));
    }
}

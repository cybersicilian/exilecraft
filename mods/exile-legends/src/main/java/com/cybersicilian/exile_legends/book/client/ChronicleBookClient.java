package com.cybersicilian.exile_legends.book.client;

import com.cybersicilian.exile_legends.book.BookPages;
import com.cybersicilian.exile_legends.book.ChroniclePages;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;

/** Opens the Chronicle's pages in the vanilla book screen, read-only. */
public final class ChronicleBookClient {
    /** Text width of a vanilla book page, in pixels. */
    private static final int PAGE_WIDTH = 114;

    private ChronicleBookClient() {}

    public static void open(ChroniclePages msg) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        List<String> lines = msg.lines();
        List<Integer> counts = new ArrayList<>(lines.size());
        for (String l : lines) counts.add(font.split(Component.literal(l), PAGE_WIDTH).size());
        List<Component> pages = new ArrayList<>();
        for (List<Integer> page : BookPages.pack(counts, BookPages.LINES_PER_PAGE, BookPages.PER_PAGE, BookPages.MAX_PAGES)) {
            StringBuilder text = new StringBuilder();
            for (int i : page) {
                if (!text.isEmpty()) text.append("\n\n");
                text.append(lines.get(i));
            }
            pages.add(Component.literal(text.toString()));
        }
        if (pages.isEmpty()) pages.add(Component.translatable("item.exile_legends.chronicle.empty"));
        mc.setScreen(new BookViewScreen(new BookViewScreen.BookAccess(pages)));
    }
}

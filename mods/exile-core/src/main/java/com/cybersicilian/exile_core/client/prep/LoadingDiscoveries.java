package com.cybersicilian.exile_core.client.prep;

import com.cybersicilian.exile.rules.hints.DiscoveryDeck;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.hints.LoadingTopics;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.fml.loading.FMLPaths;

/** One reading interval across successive screens. These public leads never touch a character's Diary. */
public final class LoadingDiscoveries {
    private static final long READ_MS = 12_000;
    private static final int GAP = 6;
    private static final int INSET = 6;
    private static final DiscoveryDeck DECK = new DiscoveryDeck(LoadingTopics.LEADS, new Random());
    private static final Set<String> KEYS = LoadingTopics.LEADS.stream().map(DiscoveryDeck.Lead::key).collect(Collectors.toSet());
    private static final Path CACHE = FMLPaths.CONFIGDIR.get().resolve("exile_core/loading_topics.txt");
    private static List<String> weights = List.of();
    private static String line = "";
    private static long since = -1;
    private static int lastWidth = -1;
    private static List<FormattedCharSequence> wrapped = List.of();

    private LoadingDiscoveries() {}

    public static void init() {
        try {
            if (Files.isRegularFile(CACHE) && Files.size(CACHE) <= 32768) {
                weights = valid(Files.readAllLines(CACHE));
                DECK.update(weights, true);
            }
        } catch (IOException e) {
            ExileCore.LOGGER.warn("Could not read loading priorities", e);
        }
        LoadingTopics.receive = LoadingDiscoveries::accept;
    }

    private static List<String> valid(List<String> keys) {
        return keys.stream().filter(KEYS::contains).toList();
    }

    /** Replace the last profile, including on a fresh character. Never save a name or server address. */
    private static void accept(LoadingTopics message) {
        List<String> next = valid(message.tickets());
        DECK.update(next, message.reset());
        if (next.equals(weights)) return;
        weights = next;
        try {
            Files.createDirectories(CACHE.getParent());
            Path pending = Files.createTempFile(CACHE.getParent(), "loading_topics", ".tmp");
            try {
                Files.write(pending, next);
                Files.move(pending, CACHE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(pending);
            }
        } catch (IOException e) {
            ExileCore.LOGGER.warn("Could not save loading priorities", e);
        }
    }

    /** Use the free side of the panel. Connect keeps the lower side for Cancel. */
    static void draw(GuiGraphics g, Font font, int x, int w, int edge, int height, boolean above) {
        if (KEYS.isEmpty() || w <= 0) return;
        long now = Util.getMillis();
        if (since < 0 || now - since >= READ_MS) {
            line = DECK.next();
            since = now;
            lastWidth = -1;
        }
        if (lastWidth != w) {
            wrapped = font.split(Component.literal(line), w);
            lastWidth = w;
        }
        int step = font.lineHeight + 1;
        int h = 2 * INSET + wrapped.size() * step - 1;
        int top = above ? edge - GAP - h : edge + GAP;
        if (top < 4 || top + h > height - 4) return;
        LoadPanel.frame(g, x, top, w, h);
        int y = top + INSET;
        for (FormattedCharSequence line : wrapped) {
            g.drawString(font, line, x + (w - font.width(line)) / 2, y, LoadPanel.PAPER, true);
            y += step;
        }
    }
}

package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.BRASS_DARK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/** One paper slip below the quest tracker. Nothing is sent to the server, and each connection has its own queue. */
final class AdvancementTracker {
    static final GoalQueue<ResourceLocation> QUEUE = new GoalQueue<>();
    private static List<GoalPath.Step<ResourceLocation>> route = List.of();
    private static long sampled = -1;
    private static int bottom;

    private AdvancementTracker() {}

    static void init(IEventBus bus) {
        bus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath("exile_core", "advancement_tracker"), (g, delta) -> render(g)));
    }

    static void clear() {
        QUEUE.clear();
        invalidate();
    }

    static void invalidate() {
        route = List.of();
        sampled = -1;
        bottom = 0;
    }

    static int bottom() { return bottom; }

    static List<GoalPath.Step<ResourceLocation>> route() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || QUEUE.first() == null) return List.of();
        long tick = mc.level.getGameTime();
        if (sampled >= 0 && tick >= sampled && tick - sampled < 5 && !route.isEmpty()
                && QUEUE.first().equals(route.getFirst().id())) return route;
        var guide = AdvancementGuide.get();
        QUEUE.retire(id -> guide.node(id) == null || guide.done(id));
        sampled = tick;
        route = QUEUE.first() == null ? List.of() : GoalPath.to(guide, QUEUE.first());
        return route;
    }

    static Component action(GoalPath.Step<ResourceLocation> next) {
        var holder = AdvancementGuide.get().node(next.id()).holder();
        var desc = holder.value().display().orElseThrow().getDescription();
        if (next.action().isEmpty() || next.action().startsWith("after")) return desc;
        return Component.translatableWithFallback("betteradvancements.criterion." + next.id() + "." + next.action(),
                desc.getString());
    }

    private static String fit(Font font, String text, int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, Math.max(0, width - font.width("…"))) + "…";
    }

    private static void render(GuiGraphics g) {
        bottom = 0;
        var mc = Minecraft.getInstance();
        if (QUEUE.first() == null || mc.player == null || mc.level == null || mc.options.hideGui
                || mc.screen != null || mc.getDebugOverlay().showDebugScreen()) return;
        var path = route();
        if (path.isEmpty()) return;
        var guide = AdvancementGuide.get();
        var goal = path.getFirst();
        var next = path.getLast();
        int w = Math.min(196, g.guiWidth() / 2 - 8), x = g.guiWidth() - w - 5;
        int y = Math.max(64, com.cybersicilian.exile_core.ask.client.QuestTracker.bottom() + 4);
        if (w < 100) return;
        boolean routed = path.size() > 1;
        int textWidth = w - 41;
        var lines = mc.font.split(action(next), textWidth);
        int rows = Math.min(3, lines.size());
        int actionY = routed ? 40 : 29;
        int h = Math.max(45, actionY + rows * 11 + 5);
        if (y + h > g.guiHeight() - 42) { x = 5; y = 64; }
        else bottom = y + h;
        LedgerInk.slip(g, x, y, w, h, true);

        // The seal belongs to the step the player can act on, even for a distant goal.
        var display = guide.node(next.id()).holder().value().display().orElseThrow();
        g.blitSprite(LedgerScreen.sprite("ribbon"), x + 13, y + 15, 9, 26);
        AdvancementChart.seal(g, x + 17, y + 17, false);
        g.renderItem(display.getIcon(), x + 9, y + 9);

        Font font = mc.font;
        int left = x + 34, right = left + textWidth;
        int titleWidth = textWidth;
        if (QUEUE.size() > 1) {
            String queued = "+" + (QUEUE.size() - 1);
            int tab = right - font.width(queued) - 4;
            g.fill(tab, y + 4, right, y + 15, RED_INK);
            LedgerInk.right(g, font, queued, right - 2, y + 6, PAPER);
            titleWidth = tab - left - 4;
        }
        String title = fit(font, guide.title(goal.id()).getString(), titleWidth);
        g.drawString(font, title, left, y + 6, RED_INK, false);
        String count = goal.done() + "/" + goal.total();
        int track = textWidth - font.width(count) - 5;
        LedgerInk.bar(g, left, y + 18, track, 5, goal.done() / (float) Math.max(1, goal.total()), RED_INK);
        LedgerInk.right(g, font, count, right, y + 17, BRASS_DARK);

        if (routed) {
            String progress = next.done() + "/" + next.total();
            String step = fit(font, display.getTitle().getString(), textWidth - font.width(progress) - 5);
            g.drawString(font, step, left, y + 29, INK, false);
            LedgerInk.right(g, font, progress, right, y + 29, BRASS_DARK);
        }
        LedgerInk.ruled(g, left - 4, y + actionY, textWidth + 4, rows, 11, 4);
        for (int i = 0; i < rows; i++) g.drawString(font, lines.get(i), left, y + actionY + i * 11, INK, false);
    }
}

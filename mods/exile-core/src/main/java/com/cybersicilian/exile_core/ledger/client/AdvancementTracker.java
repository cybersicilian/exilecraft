package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;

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
        var lines = mc.font.split(action(next), w - 14);
        int rows = Math.min(3, lines.size()), h = 39 + rows * 10;
        if (y + h > g.guiHeight() - 42) { x = 5; y = 64; }
        else bottom = y + h;
        LedgerInk.slip(g, x, y, w, h, true);
        int right = x + w - 7;
        String count = goal.done() + "/" + goal.total() + (QUEUE.size() > 1 ? " +" + (QUEUE.size() - 1) : "");
        g.drawString(mc.font, fit(mc.font, guide.title(goal.id()).getString(), w - 20 - mc.font.width(count)),
                x + 7, y + 6, LedgerScreen.RED_INK, false);
        LedgerInk.right(g, mc.font, count, right, y + 6, LedgerScreen.BRASS_DARK);
        LedgerInk.bar(g, x + 7, y + 16, w - 14, 4, goal.done() / (float) Math.max(1, goal.total()), LedgerScreen.RED_INK);
        var display = guide.node(next.id()).holder().value().display().orElseThrow();
        LedgerInk.smallItem(g, display.getIcon(), x + 7, y + 24);
        String progress = path.size() > 1 ? next.done() + "/" + next.total() : "";
        String title = path.size() > 1 ? display.getTitle().getString() : tr("advancements.todo").getString();
        g.drawString(mc.font, fit(mc.font, title, w - 31 - mc.font.width(progress)),
                x + 19, y + 24, LedgerScreen.INK, false);
        LedgerInk.right(g, mc.font, progress, right, y + 24, LedgerScreen.BRASS_DARK);
        for (int i = 0; i < rows; i++) g.drawString(mc.font, lines.get(i), x + 7, y + 35 + i * 10, LedgerScreen.INK, false);
    }
}

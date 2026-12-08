package com.cybersicilian.exile_core.ask.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.ask.Asks;
import com.cybersicilian.exile_core.ask.Tracker;
import com.cybersicilian.exile_core.ledger.client.LedgerScreen;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The quests you have taken on, pinned to the screen's top right corner (#2683, Ian 2026-12-07: "active quests should
 * show in a privileged area"). A Dusk panel, one row each: the thing wanted as an icon with how many, who asked, where
 * (the town, or the town to fetch it from), and the days left, red on the last; a gilt "?" and a lit name when you hold
 * what they want, as over the giver's head. Ready ones first, then the soonest due; past {@link #MOST} the rest are
 * counted. The Plan's pinned list stands under it ({@link #bottom}).
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class QuestTracker {
    private static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "quest_tracker");
    static final int W = 140, ROW = 20, PAD = 6, MOST = 5, TOP = 4, RIGHT = 4, MORE_H = 10, ALPHA = 225;

    private static Tracker.Quests quests = Tracker.Quests.NONE;

    static {
        Tracker.onQuests = q -> quests = q;
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> quests = Tracker.Quests.NONE);
    }

    private QuestTracker() {}

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent e) {
        e.registerAboveAll(LAYER, (g, delta) -> render(g));
    }

    /** The panel's bottom edge while it shows, else 0: what stands under it in the corner starts below this. */
    public static int bottom() {
        Minecraft mc = Minecraft.getInstance();
        return shown(mc) ? top(mc) + height(quests.held().size()) : 0;
    }

    /**
     * The panel's top: under vanilla's effect icons, which hold the same corner (good ones in a row ending 25 down,
     * harmful ones in a second row ending 51 down), else {@link #TOP}.
     */
    static int top(Minecraft mc) {
        int under = 0;
        for (MobEffectInstance e : mc.player.getActiveEffects()) {
            if (e.showIcon()) under = Math.max(under, e.getEffect().value().isBeneficial() ? 25 : 51);
        }
        return under == 0 ? TOP : under + 3;
    }

    /** The panel's height for {@code n} quests. */
    static int height(int n) {
        return 2 * PAD + Math.min(n, MOST) * ROW - 2 + (n > MOST ? MORE_H : 0);
    }

    /** Days left on {@code due} counted from {@code today}: 1 on the last day it stands. */
    static long daysLeft(long due, long today) {
        return due - today + 1;
    }

    private static boolean shown(Minecraft mc) {
        return mc.player != null && mc.level != null && !mc.options.hideGui && !quests.held().isEmpty()
                && !mc.getDebugOverlay().showDebugScreen() && !(mc.screen instanceof LedgerScreen);
    }

    private static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (!shown(mc)) return;
        Font font = mc.font;
        List<Asks.Held> held = quests.held();
        int n = held.size(), x = g.guiWidth() - W - RIGHT, y = top(mc);
        DuskArt.panel(g, x, y, W, height(n), ALPHA);
        int ry = y + PAD, ix = x + PAD, tx = ix + 19, right = x + W - PAD;
        for (int i = 0; i < Math.min(n, MOST); i++, ry += ROW) row(g, font, held.get(i), ix, tx, right, ry);
        if (n > MOST) g.drawString(font, "+" + (n - MOST), tx, ry, DuskArt.opaque(Dusk.MUTED), false);
    }

    private static void row(GuiGraphics g, Font font, Asks.Held h, int ix, int tx, int right, int ry) {
        if (!h.icon().isEmpty()) {
            g.renderItem(h.icon(), ix, ry + 1);
            g.renderItemDecorations(font, h.icon(), ix, ry + 1);
        }
        long days = daysLeft(h.ask().due(), quests.today());
        String left = h.ask().due() == Long.MAX_VALUE ? "" : days + "d";
        int leftW = font.width(left), markW = h.ready() ? font.width("?") + 2 : 0;
        String giver = font.plainSubstrByWidth(h.giver().getString(), right - tx - markW);
        g.drawString(font, giver, tx, ry + 1, DuskArt.opaque(h.ready() ? Dusk.GILT_HI : Dusk.TEXT), false);
        if (h.ready()) g.drawString(font, "?", right - markW + 2, ry + 1, DuskArt.opaque(Dusk.GILT_HI), false);
        String where = font.plainSubstrByWidth(h.where().getString(), right - tx - leftW - 3);
        g.drawString(font, where, tx, ry + 11, DuskArt.opaque(Dusk.MUTED), false);
        g.drawString(font, left, right - leftW, ry + 11, DuskArt.opaque(days <= 1 ? Dusk.HEALTH : Dusk.MUTED), false);
    }
}

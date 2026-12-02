package com.cybersicilian.exile_core.hud.client;

import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A boss's bar: its name with the letters set apart, then a long thin bar between two gilt diamonds, notched where the
 * fight has stages. A bar another mod has already drawn its own way is left alone.
 */
final class BossBars {
    static final int W = 200, H = 4;

    private BossBars() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BossBars::draw);
    }

    private static void draw(CustomizeGuiOverlayEvent.BossEventProgress e) {
        e.setCanceled(true);
        GuiGraphics g = e.getGuiGraphics();
        int cx = g.guiWidth() / 2, x = cx - W / 2, y = e.getY() + 2;
        BossEvent boss = e.getBossEvent();
        Component name = Component.literal(boss.getName().getString().toUpperCase(java.util.Locale.ROOT));
        DuskArt.spaced(g, Minecraft.getInstance().font, name, cx, e.getY() - 9, 0xFFF0E4C8, 2);
        DuskArt.bar(g, x, y, W, H, boss.getProgress(), colour(boss.getColor()), false);
        int stages = switch (boss.getOverlay()) {
            case PROGRESS -> 0;
            case NOTCHED_6 -> 6;
            case NOTCHED_10 -> 10;
            case NOTCHED_12 -> 12;
            case NOTCHED_20 -> 20;
        };
        for (int i = 1; i < stages; i++) g.fill(x + W * i / stages, y, x + W * i / stages + 1, y + H, DuskArt.argb(Dusk.EDGE, 200));
        for (int ex : new int[]{x - 4, x + W + 3}) {
            DuskArt.diamond(g, ex, y + 1, 3, DuskArt.opaque(Dusk.EDGE));
            DuskArt.diamond(g, ex, y + 1, 2, DuskArt.opaque(Dusk.GILT));
            DuskArt.diamond(g, ex, y + 1, 1, DuskArt.shade(colour(boss.getColor()), 0.65f, 0));
        }
    }

    private static int colour(BossEvent.BossBarColor c) {
        return switch (c) {
            case RED, PINK -> Dusk.BOSS;
            case BLUE -> 0x3F6FB8;
            case GREEN -> 0x5C8A3A;
            case YELLOW -> 0xC08A2C;
            case PURPLE -> 0x7A4AA8;
            case WHITE -> 0xB8AE9C;
        };
    }
}

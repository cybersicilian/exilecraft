package com.cybersicilian.exile_core.hud.client;

import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;

/**
 * What you wear that needs you, beside the hotbar: armour (#326) and accessories (#281, from the Curios compat) that
 * are nearly spent, spent or cooling down. Sound gear shows nothing. A piece's bar runs under its icon, a spent piece
 * is veiled and crossed in red, and a cooldown darkens the icon.
 */
public final class HudStrip {
    /** What a source of badges reads each frame; an empty list shows nothing. */
    @FunctionalInterface
    public interface Source {
        List<HudBadge> read(LocalPlayer player, float partialTick);
    }

    /** Source order, nearest the hotbar first. */
    public static final int ORDER_ARMOUR = 0, ORDER_CURIOS = 10;
    static final int ICON = HudStripLayout.ICON;
    static final int BROKEN = 0xFFB8352B;

    record Entry(ResourceLocation id, int order, Source source) {}

    static final List<Entry> SOURCES = new ArrayList<>();

    private HudStrip() {}

    /** Adds (or replaces, by id) a source of badges. Client side only; call it during client setup. */
    public static synchronized void add(ResourceLocation id, int order, Source source) {
        SOURCES.removeIf(e -> e.id.equals(id));
        SOURCES.add(new Entry(id, order, source));
        SOURCES.sort(Comparator.comparingInt(Entry::order));
    }

    /** Every badge that needs showing, in source order. */
    static synchronized List<HudBadge> read(LocalPlayer p, float partialTick) {
        List<HudBadge> out = new ArrayList<>();
        for (Entry e : SOURCES) {
            List<HudBadge> badges = e.source.read(p, partialTick);
            if (badges != null) for (HudBadge b : badges) if (HudStripLayout.needed(b.left(), b.cooldown())) out.add(b);
        }
        return out;
    }

    /** Draws the badges from {@code x} outward, two to a column, standing on {@code bottom}. */
    static void render(GuiGraphics g, List<HudBadge> badges, int x, int bottom) {
        for (int i = 0; i < badges.size(); i++) badge(g, badges.get(i), HudStripLayout.x(x, i), HudStripLayout.y(bottom, i));
    }

    static void badge(GuiGraphics g, HudBadge b, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(ICON / 16f, ICON / 16f, 1f);
        g.renderItem(b.icon(), 0, 0);
        g.pose().popPose();
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);   // over the item
        if (b.cooldown() > 0f) {
            int cd = HudStripLayout.cooldownHeight(b.cooldown());
            g.fill(x, y + ICON - cd, x + ICON, y + ICON, 0x99000000);
        }
        if (b.broken()) {
            g.fill(x, y, x + ICON, y + ICON, DuskArt.argb(Dusk.PANEL, 150));
            HudPlate.line(g, x, y, x + ICON - 1, y + ICON - 1, BROKEN);
            HudPlate.line(g, x + ICON - 1, y, x, y + ICON - 1, BROKEN);
        }
        if (HudStripLayout.showsBar(b.left())) {
            g.fill(x, y + ICON, x + ICON, y + ICON + 1, 0xFF000000);
            g.fill(x, y + ICON, x + HudStripLayout.barFill(b.left()), y + ICON + 1, 0xFF000000 | b.barColour());
        }
        g.pose().popPose();
    }
}

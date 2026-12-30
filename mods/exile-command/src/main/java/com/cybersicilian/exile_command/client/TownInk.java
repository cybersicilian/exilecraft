package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.work.WorkPriority;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Dusk's palette, restrained alternating rows and common controls for the town tables. */
final class TownInk {
    static final int BG = 0xFF000000 | Dusk.PANEL, EDGE = 0xFF000000 | Dusk.EDGE,
            HEAD = 0xFF000000 | Dusk.SLOT_HI, BED = 0xFF000000 | Dusk.SLOT, RULE = 0xFF000000 | Dusk.SLOT_EDGE,
            SELECT = 0xFF000000 | Dusk.BUTTON_LIT, GOLD = 0xFF000000 | Dusk.GILT_HI,
            INK = 0xFF000000 | Dusk.TEXT, DIM = 0xFF000000 | Dusk.MUTED, SEAM = 0xFF000000 | Dusk.LINE,
            WARN = 0xFFFFBB70, GREEN = 0xFF000000 | Dusk.UNCOMMON, PALE = 0xFFB6D3DD;
    private TownInk() {}

    static Component word(String key, Object... args) {
        return Component.translatable("town.exile_command." + key, args);
    }

    /** Read the same labels that appear on focus, without announcing passive refreshes. */
    static void announce(java.util.List<Component> lines) {
        if (lines.isEmpty()) return;
        var message = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            if (i != 0) message.append(". ");
            message.append(lines.get(i));
        }
        net.minecraft.client.Minecraft.getInstance().getNarrator().sayNow(message);
    }

    static int tone(int n) { return n < 0 ? DIM : n < 35 ? WARN : n >= 65 ? GREEN : INK; }

    static void label(GuiGraphics g, Font f, String s, int x, int y, int width, int ink) {
        if (width < 5 || s.isEmpty()) return;
        if (f.width(s) > width) s = f.plainSubstrByWidth(s, Math.max(0, width - f.width("…"))) + "…";
        g.drawString(f, s, x, y, ink, false);
    }

    /** Keep the cursor and the ground free. Both planning trays use the same narrow status strip. */
    static void planningHint(GuiGraphics g, Font font, int width, int y, Component message, boolean warn) {
        planningHint(g, font, width, y, message, warn, false);
    }

    static void planningHint(GuiGraphics g, Font font, int width, int y, Component message, boolean warn, boolean join) {
        String text = message.getString();
        int pad = (warn ? 17 : 5) + (join ? 14 : 0);
        int w = Math.min(width - 12, font.width(text) + pad + 5);
        int x = (width - w) / 2;
        g.fill(x, y, x + w, y + 14, BG);
        if (warn) cross(g, x + 8, y + 7);
        if (join) {
            int left = x + pad - 14;
            for (int i = 0; i <= 4; i++) {
                g.fill(left + i, y + 3 + i, left + i + 2, y + 5 + i, GOLD);
                g.fill(left + i, y + 11 - i, left + i + 2, y + 13 - i, GOLD);
            }
            g.fill(left + 5, y + 7, left + 11, y + 9, GOLD);
        }
        label(g, font, text, x + pad, y + 3, w - pad - 4, warn ? WARN : INK);
    }

    static void cross(GuiGraphics g, int x, int y) {
        g.fill(x - 5, y - 5, x + 6, y + 6, BG);
        for (int i = -3; i <= 3; i++) {
            g.fill(x + i, y + i, x + i + 1, y + i + 1, WARN);
            g.fill(x + i, y - i, x + i + 1, y - i + 1, WARN);
        }
    }

    static void icon(GuiGraphics g, Item icon, int cx, int cy) {
        g.pose().pushPose();
        g.pose().translate(cx - 6, cy - 6, 0);
        g.pose().scale(0.75f, 0.75f, 1);
        g.renderItem(new ItemStack(icon), 0, 0);
        g.pose().popPose();
    }

    static void row(GuiGraphics g, int x, int y, int w, int h, int i, boolean over, boolean focus) {
        g.fill(x, y, x + w, y + h, focus ? SELECT : over ? HEAD : (i & 1) == 0 ? BG : BED);
        if (focus || over) g.fill(x, y + 1, x + 2, y + h - 1, focus ? GOLD : SEAM);
    }

    static void meter(GuiGraphics g, int x, int y, int w, int n, int color) {
        g.fill(x, y, x + w, y + 2, RULE);
        int mark = Math.clamp((long) n * w / 100, 0, w);
        if (mark > 0) g.fill(x, y, x + mark, y + 2, color);
    }

    static void priority(GuiGraphics g, Font f, int x, int y, int w, int h, WorkPriority rank,
                         boolean editable, boolean selected) {
        int cx = x + w / 2, cy = y + h / 2;
        int color = !editable ? DIM : switch (rank) {
            case FIRST -> GOLD;
            case NORMAL -> INK;
            case LAST -> PALE;
            case OFF -> DIM;
        };
        int surface = selected ? SELECT : rank == WorkPriority.FIRST && editable ? 0xFF48371C : BED;
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, surface);
        if (selected) g.renderOutline(x + 1, y + 1, w - 2, h - 2, GOLD);
        if (rank == WorkPriority.OFF) {
            g.fill(cx - 3, cy - 4, cx - 1, cy + 4, color);
            g.fill(cx + 1, cy - 4, cx + 3, cy + 4, color);
        } else {
            String value = Integer.toString(rank.number);
            g.drawString(f, value, cx - f.width(value) / 2, cy - 4, color, false);
        }
    }

    static void target(GuiGraphics g, int x, int y, int color) {
        g.renderOutline(x - 4, y - 4, 9, 9, color);
        g.fill(x, y - 6, x + 1, y - 2, color);
        g.fill(x, y + 3, x + 1, y + 7, color);
        g.fill(x - 6, y, x - 2, y + 1, color);
        g.fill(x + 3, y, x + 7, y + 1, color);
        g.fill(x, y, x + 1, y + 1, color);
    }

    static String rank(WorkPriority priority) {
        return word("rank." + priority.number).getString();
    }
}

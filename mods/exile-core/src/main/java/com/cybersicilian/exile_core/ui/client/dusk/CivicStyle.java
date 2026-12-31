package com.cybersicilian.exile_core.ui.client.dusk;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Shared ink and type for in-world civic tables, their inspectors and the Council. */
public final class CivicStyle {
    private CivicStyle() {}

    public static final int BASE = 0xFF171B1C, SURFACE = 0xFF202527, ROW = 0xFF24292A,
            DIVIDER = 0xFF454B49, ACCENT = 0xFFFFD078, TEXT = 0xFFF2EBD8, SECONDARY = 0xFFC9C6BC,
            LINK = 0xFF91D5E7, POSITIVE = 0xFFA8E698, CAUTION = 0xFFFFAE7A, FOCUS = 0xFF4B3E2D;

    /** Preserve full names. Use the larger face only when its whole line fits the existing hit area. */
    public static void heading(GuiGraphics g, Font f, String value, int x, int y, int room, int height, int ink) {
        if (room < 5 || value.isBlank()) return;
        int width = f.width(value);
        if (width > room)
            value = f.plainSubstrByWidth(value, Math.max(0,room - f.width("…"))) + "…";
        if (height >= 14 && width * 3 <= room * 2) {
            var pose = g.pose();
            pose.pushPose();
            try {
                pose.translate(x, y + (height - 14) / 2, 0);
                pose.scale(1.5f,1.5f,1.0f);
                g.drawString(f, value, 0, 0, ink, false);
            } finally { pose.popPose(); }
        } else g.drawString(f, value, x, y + Math.max(0, (height - 9) / 2), ink, false);
    }
}

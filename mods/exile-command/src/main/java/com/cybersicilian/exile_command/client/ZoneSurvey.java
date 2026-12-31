package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.TownInk.*;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** The overview and its return action share a slot. Narrow windows fold the table until the player returns. */
final class ZoneSurvey {
    private final TacticalScreen screen;
    private ZoneFrame before;

    ZoneSurvey(TacticalScreen screen) { this.screen = screen; }
    boolean active() { return before != null; }
    boolean compact() { return active() && ZoneFrame.compact(screen.width); }
    void leave() { before = null; }

    void locate(DistrictTray.Shown row) {
        frame(List.of(row.plot()), ZoneFrame.compact(screen.width));
    }

    void toggle() {
        if (active()) {
            TacticalView.frame(before);
            leave();
        } else frame(DistrictTray.book().stream().map(DistrictTray.Shown::plot).toList(), true);
    }

    private void frame(List<ZoneShape> plots, boolean reversible) {
        ZoneFrame next = ZoneFrame.fit(plots, screen.width, screen.height, TacticalView.verticalScale());
        if (next == null) return;
        if (reversible && before == null) before = TacticalView.frame();
        TacticalView.frame(next);
    }

    Component hint() { return word(active() ? "restore_view" : "district_overview"); }

    private int left() { return screen.width - ZoneFrame.RESTORE - 4; }
    private int top() { return ZoneFrame.TOP; }

    boolean contains(double mx, double my) {
        return mx >= left() && mx < left() + ZoneFrame.RESTORE && my >= top() && my < top() + TownGrid.ROW;
    }

    void reserve(MapCaptions captions) {
        captions.reserve(left(), top(), ZoneFrame.RESTORE, TownGrid.ROW);
    }

    void returnButton(GuiGraphics g, Font f, int mx, int my) {
        int x = left(), y = top();
        boolean hover = contains(mx, my);
        g.fill(x, y, x + ZoneFrame.RESTORE, y + TownGrid.ROW, hover ? SELECT : BG);
        g.renderOutline(x, y, ZoneFrame.RESTORE, TownGrid.ROW, hover ? GOLD : EDGE);
        symbol(g, x + 9, y + 9, true, GOLD);
        label(g, f, hint().getString(), x + 19, y + 5, ZoneFrame.RESTORE - 21, INK);
    }

    /** Frame corners to expand. Inward corners to return. */
    static void symbol(GuiGraphics g, int cx, int cy, boolean back, int color) {
        for (int dx : new int[]{-1, 1}) for (int dy : new int[]{-1, 1}) {
            int x = cx + 6 * dx, y = cy + 6 * dy;
            int ax = cx + 2 * dx, ay = cy + 2 * dy;
            int px = back ? ax : x, py = back ? ay : y;
            g.fill(Math.min(x, ax), py, Math.max(x, ax) + 1, py + 1, color);
            g.fill(px, Math.min(y, ay), px + 1, Math.max(y, ay) + 1, color);
        }
    }
}

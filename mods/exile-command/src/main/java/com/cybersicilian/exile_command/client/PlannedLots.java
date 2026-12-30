package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.command.BuildQueue.Mode;
import com.cybersicilian.exile_command.net.StampNetwork;
import com.cybersicilian.exile_command.net.StampNetwork.Pin;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** Visible work in the Build tray. A foundation marker opens that exact site, even on another page. */
final class PlannedLots {
    private PlannedLots() {}
    private static final int RADIUS = 8;

    private static double[] center(Pin pin, TacticalScreen screen) {
        if (!FogOfWar.sees(pin.middle())) return null;
        var at = pin.origin();
        return TacticalView.project(new Vec3(at.getX() + pin.width() * 0.5,
                at.getY() + 2.5, at.getZ() + pin.depth() * 0.5), screen.width, screen.height);
    }

    /** Pick the closest visible marker. Clicking beside it is still a unit selection. */
    static Pin hit(StampNetwork.Book book, TacticalScreen screen, double x, double y) {
        double best = RADIUS * RADIUS;
        Pin found = null;
        for (Pin pin : book.pins()) {
            double[] at = center(pin, screen);
            if (at == null) continue;
            double dx = at[0] - x, dy = at[1] - y, d = dx * dx + dy * dy;
            if (d <= best) {
                best = d;
                found = pin;
            }
        }
        return found;
    }

    static void render(StampNetwork.Book book, TacticalScreen screen, GuiGraphics g, Font f, int mx, int my, boolean pick) {
        Pin hovered = pick ? hit(book, screen, mx, my) : null;
        for (Pin pin : book.pins()) {
            double[] at = center(pin, screen);
            if (at == null) continue;
            int x = (int) Math.round(at[0]), y = (int) Math.round(at[1]);
            if (x < 0 || y < 0 || x >= screen.width || y >= screen.height) continue;
            int ink = pin.mode().held() ? 0xFFD1C8B4 : pin.mode() == Mode.FIRST ? 0xFFFFD27F : 0xFF91DFE1;
            var symbol = switch (pin.mode()) { case DRAFT -> "□"; case PAUSED -> "⏸"; case FIRST -> "↑"; case NORMAL -> "◇"; };
            Vec3 corner = Vec3.atLowerCornerOf(pin.origin()).add(0, 1.12, 0);
            Vec3 east = corner.add(pin.width(), 0, 0);
            Vec3 south = corner.add(0, 0, pin.depth());
            Vec3 opposite = east.add(0, 0, pin.depth());
            int color = pin == hovered ? 0xFFFFFFFF : ink;
            Draw.path(g, screen.width, screen.height, corner, east, color);
            Draw.path(g, screen.width, screen.height, east, opposite, color);
            Draw.path(g, screen.width, screen.height, opposite, south, color);
            Draw.path(g, screen.width, screen.height, south, corner, color);
            if (!pick) continue;
            g.fill(x - 7, y - 7, x + 7, y + 7, 0xEA201C1A);
            g.renderOutline(x - 7, y - 7, 14, 14, color);
            g.drawCenteredString(f, symbol, x, y - 4, color);
        }
        if (hovered != null) g.renderComponentTooltip(f, List.of(StampTray.name(hovered.blueprint()),
                Component.translatable("city.exile_command.inspect")), mx, my);
    }
}

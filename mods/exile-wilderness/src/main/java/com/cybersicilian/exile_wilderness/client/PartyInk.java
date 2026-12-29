package com.cybersicilian.exile_wilderness.client;

import static com.cybersicilian.exile_wilderness.client.AtlasSymbols.text;

import com.cybersicilian.exile_core.company.client.CompanyClient;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasPin;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasView;
import com.cybersicilian.exile_wilderness.world.atlas.PartyMap;
import com.cybersicilian.exile_wilderness.world.atlas.PartySignals;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Double pennants are shared. A pulsing crosshair is a ping. Both retain the sender's original estimate. */
final class PartyInk {
    private static final int INK = 0xFF22150B, TEAL = 0xFF50F2CE, LIGHT = 0xFFFFEF9B;

    private static final float[] COS = new float[64], SIN = new float[64];
    static {
        for (int i = 0; i < COS.length; i++) {
            COS[i] = (float) Math.cos(i * Math.PI / 32);
            SIN[i] = (float) Math.sin(i * Math.PI / 32);
        }
    }

    private PartyInk() {}

    static UUID party() {
        var party = CompanyClient.view().party();
        return party == null ? PartySignals.NONE : party.id();
    }

    static List<PartyMap.Entry> entries(String dim) {
        return PartySignals.visible(party(), dim);
    }

    static PartyMap.Entry own(AtlasView view, String dim, double mx, double my) {
        UUID self = CompanyClient.view().self();
        PartyMap.Entry best = null;
        double nearest = Double.POSITIVE_INFINITY;
        for (var entry : entries(dim)) {
            if (entry.ping() || !entry.author().equals(self)) continue;
            double dx = view.x(entry.pin().x() + 0.5) - mx;
            double dy = view.y(entry.pin().z() + 0.5) - my;
            double d = dx * dx + dy * dy;
            if (Math.abs(dx) <= 7 && dy >= -3 && dy <= 9 && d < nearest) {
                best = entry;
                nearest = d;
            }
        }
        return best;
    }

    /** Clicking a ping at the rim goes straight to it, including beyond the widest map scale. */
    static AtlasPin edgePing(AtlasView view, String dim, long now, double mx, double my) {
        for (var entry : entries(dim).reversed()) {
            if (!entry.ping() || !entry.active(now)) continue;
            var pin = entry.pin();
            var at = view.locate(pin.x() + 0.5, pin.z() + 0.5, 9);
            if (!at.inside() && Math.abs(mx - at.x()) <= 7 && Math.abs(my - at.y()) <= 7) return pin;
        }
        return null;
    }

    static Component accuracy(int radius) {
        return radius == 0 ? text("exact") : text("accuracy", radius);
    }

    /** Dotted circumference in map pixels. Small radii still have a numeric reading at distant zooms. */
    static void circle(GuiGraphics g, int x, int y, float radius, int color) {
        if (radius < 2) return;
        int step = radius < 6 ? 8 : radius < 12 ? 4 : radius < 24 ? 2 : 1;
        for (int i = 0; i < COS.length; i += step) {
            int dx = Math.round(radius * COS[i]), dy = Math.round(radius * SIN[i]);
            g.fill(x + dx, y + dy, x + dx + 1, y + dy + 1, color);
        }
    }

    static void draw(GuiGraphics g, AtlasView view, String dim, double px, double pz, long now,
                     boolean mini, boolean hover, int mx, int my, List<Component> tips) {
        for (var entry : entries(dim)) {
            if (!entry.active(now)) continue;
            var pin = entry.pin();
            double bx = pin.x() + 0.5, bz = pin.z() + 0.5;
            var at = view.locate(bx, bz, mini ? 4 : 9);
            if (!at.inside() && !entry.ping()) {
                int[] p = view.plate();
                if (view.x(bx) < p[0] || view.x(bx) >= p[2] || view.y(bz) < p[1] || view.y(bz) >= p[3]) continue;
            }
            int x = (int) Math.round(entry.ping() ? at.x() : view.x(bx));
            int y = (int) Math.round(entry.ping() ? at.y() : view.y(bz));
            boolean hot = hover && Math.abs(mx - x) <= 7 && my >= y - 9 && my <= y + (entry.ping() ? 6 : 3);
            if (entry.ping()) {
                int r = mini ? 4 : 7;
                if (!at.inside()) AtlasSymbols.pointer(g, view, at, LIGHT, mini);
                g.renderOutline(x - r, y - r, 2 * r + 1, 2 * r + 1, INK);
                g.renderOutline(x - r + 1, y - r + 1, 2 * r - 1, 2 * r - 1, LIGHT);
                g.fill(x - 2, y, x + 3, y + 1, LIGHT);
                g.fill(x, y - 2, x + 1, y + 3, LIGHT);
                circle(g, x, y, r + (PartyMap.LIFE - (entry.until() - now)) % 20 * (mini ? 0.25f : 0.55f), LIGHT);
            } else {
                int h = mini ? 5 : 8;
                g.fill(x - h, y - h - 1, x + 2, y - h + 3, INK);
                g.fill(x - h + 1, y - h, x, y - h + 2, TEAL);
                g.fill(x - 1, y - h, x + 2, y + 1, INK);
                g.fill(x, y - h, x + 1, y + 1, TEAL);
                g.fill(x - h + 2, y - h + 3, x, y - h + 4, TEAL);
            }
            if (hot) {
                if (!entry.ping() || at.inside()) circle(g, x, y, pin.radius() * view.ppb(), TEAL);
                long distance = Math.round(Math.hypot(bx - px, bz - pz));
                tips.add(entry.ping() ? text("ping_by", entry.by(), (entry.until() - now + 19) / 20)
                        : text("shared_by", pin.name(), entry.by()));
                tips.add(text("reading", distance, accuracy(pin.radius())));
                if (entry.ping() && !at.inside() && net.minecraft.client.Minecraft.getInstance().screen instanceof AtlasScreen) {
                    tips.add(text("centre_ping"));
                }
            }
        }
    }
}

package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.TownInk.*;

import com.cybersicilian.exile_command.client.DistrictTray.Shown;
import com.cybersicilian.exile_core.ui.client.dusk.CivicGlyph;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** A local chart of accepted plots. It touches no chunks, visibility rules or order packets. */
final class ZonePlan {
    private DistrictMap whole, map;
    private List<Shown> ink = List.of();
    private List<ZoneNames.Tag> tags = List.of();
    private UUID town;
    private boolean active, dragging, drawn;
    private int selected = -1;

    boolean active() { return active; }

    void toggle() { if (active) close(); else active = true; }

    void close() {
        active = dragging = drawn = false;
        map = whole = null;
        town = null;
        ink = List.of();
        tags = List.of();
        selected = -1;
    }

    private void fit(DistrictMap.Frame box, int x, int z) {
        var book = DistrictTray.book();
        if (map != null && ink == book && box.equals(map.box()) && DistrictTray.town().equals(town)) return;
        var next = DistrictMap.fit(box, book.stream().map(Shown::plot).toList(), x, z);
        if (!DistrictTray.town().equals(town) || !next.equals(whole)) {
            map = next;
            dragging = false;
        }
        whole = next;
        town = DistrictTray.town();
        ink = book;
        drawn = false;
    }

    boolean current(DistrictMap.Frame box) {
        return active && drawn && map != null && box.equals(map.box()) && ink == DistrictTray.book()
                && DistrictTray.town().equals(town);
    }

    int hover(DistrictMap.Frame box, double mx, double my) {
        if (!current(box) || !box.land(mx, my) || dragging) return -1;
        int x = (int) Math.floor(map.worldX(mx)), z = (int) Math.floor(map.worldZ(my));
        int road = -1;
        for (var d : ink) if (d.cells().contains(x, z)) {
            if (!d.kind().crosses()) return d.view().id();
            road = d.view().id();
        }
        // A displaced label is an extra target in unused space. It never steals someone else's land.
        if (road >= 0) return road;
        for (var t : tags) if (t.box().contains((int) mx, (int) my)) return t.district();
        return -1;
    }

    int drawnSelection() { return selected; }

    void zoom(DistrictMap.Frame box, double mx, double my, double wheel) {
        if (!current(box) || dragging) return;
        var next = map.zoom(mx, my, wheel, whole);
        if (next == map) return;
        map = next;
        drawn = false;
    }

    void reset() {
        map = whole;
        drawn = false;
        dragging = false;
    }

    void grab(DistrictMap.Frame box, double x, double y) {
        dragging = current(box) && box.land(x, y) && map.zoomed();
    }

    boolean drag(double dx, double dy) {
        if (!dragging) return false;
        map = map.drag(dx, dy, whole);
        drawn = false;
        return true;
    }

    void release() { dragging = false; }

    void draw(GuiGraphics g, Font font, int width, int height, int postX, int postZ, int focus, int choice,
              int mx, int my) {
        var box = DistrictMap.Frame.fit(width, height);
        fit(box, postX, postZ);
        int l = box.left(), r = box.right(), top = box.north(), end = box.south();
        g.fill(l, box.top(), r, box.bottom(), BG);
        g.renderOutline(l, box.top(), box.width(), box.bottom() - box.top(), SEAM);
        g.enableScissor(l + 2, top, r - 2, end);
        try {
            g.fill(l + 2, top, r - 2, end, 0xFF192326);
            grid(g, box);
            var mesh = new ZoneMesh(width, height, map::corner, ZoneLayer.batch(g), map.step() / 4);
            for (var d : ink) if (d.view().id() == focus) mesh.add(d.plot(), true, d.view().priority() == 0, false);
            for (var d : ink) if (d.view().id() != focus)
                mesh.add(d.plot(), false, d.view().priority() == 0, focus >= 0);
            mesh.finish();
            g.flush();
            var space = box.space(width, height);
            int x = (int) Math.round(map.x(postX + .5)), y = (int) Math.round(map.y(postZ + .5));
            if (box.land(x, y) && map.step() >= 2.5) {
                // The chart uses only the known post position, no inferred building or worker locations.
                g.fill(x - 6, y - 6, x + 7, y + 7, BG);
                CivicGlyph.CAMP.draw(g, x - 5, y - 5);
                space.reserve(x - 6, y - 6, 13, 13);
            }
            if (box.land(x, y) && map.step() < 2.5) {
                g.fill(x - 2, y - 2, x + 3, y + 3, BG);
                g.fill(x - 1, y - 1, x + 2, y + 2, GOLD);
            }
            tags = ZoneNames.draw(g, font, mesh, space, ink, d -> d.view().id() == focus, true, box.width(), map);
        } finally {
            g.disableScissor();
        }
        header(g, font, box, mx, my);
        selected = choice == focus ? choice : -1;
        footer(g, font, box, focus, mx, my);
        drawn = true;
    }

    private void grid(GuiGraphics g, DistrictMap.Frame b) {
        int step = map.interval();
        int x0 = (int) Math.ceil(map.worldX(b.left()) / step);
        int z0 = (int) Math.ceil(map.worldZ(b.north()) / step);
        for (int i = x0; (double)i * step < map.worldX(b.right()); i++) {
            int x = (int) Math.round(map.x((double)i * step));
            g.fill(x, b.north(), x + 1, b.south(), (i & 3) == 0 ? 0xFF304041 : 0xFF222F32);
        }
        for (int i = z0; (double)i * step < map.worldZ(b.south()); i++) {
            int y = (int) Math.round(map.y((double)i * step));
            g.fill(b.left(), y, b.right(), y + 1, (i & 3) == 0 ? 0xFF304041 : 0xFF222F32);
        }
    }

    private void header(GuiGraphics g, Font f, DistrictMap.Frame b, int mx, int my) {
        int x = b.left() + 4, y = b.top() + 2;
        // North arrow and a measured grid interval, in blocks.
        g.fill(x + 6, y + 3, x + 7, y + 13, GOLD);
        for (int i = 0; i < 5; i++) g.fill(x + 6 - i, y + i + 2, x + 7 + i, y + i + 3, GOLD);
        g.drawString(f, word("map_north").getString(), x + 13, y + 4, GOLD, false);
        int line = (int) Math.round(map.interval() * map.step());
        int sx = x + 26;
        g.fill(sx, y + 9, sx + line + 1, y + 10, INK);
        for (int a = sx; a <= sx + line; a += line) g.fill(a, y + 5, a + 1, y + 10, INK);
        label(g, f, word(map.interval() == 1 ? "map_one" : "map_scale", map.interval()).getString(), sx + line + 5, y + 4,
                b.fitButton() - sx - line - 7, INK);
        if (map.zoomed()) button(g, f, b.fitButton(), y, DistrictMap.Frame.FIT, "map_fit", b.fitButton(mx,my));
        button(g, f, b.world(), y, DistrictMap.Frame.WORLD, "map_back", b.world(mx,my));
    }

    private void footer(GuiGraphics g, Font f, DistrictMap.Frame b, int focus, int mx, int my) {
        int x = b.left() + 5, y = b.south() + 1;
        var row = ink.stream().filter(d -> d.view().id() == focus).findFirst().orElse(null);
        if (row == null) {
            label(g, f, word("map_action").getString(), x, y + 5, b.width() - 10, DIM);
            return;
        }
        FieldGlyph.of(row.kind()).center(g, x + 6, y + 8);
        ZoneLayer.seal(g, row.mark(), x + 20, y + 8);
        var msg = word("map_area", row.view().name(), row.cells().size());
        label(g, f, msg.getString(), x + 29, y + 5, b.find() - x - 32, INK);
        if (selected == focus) button(g, f, b.find(), y, DistrictMap.Frame.FIND, "map_find", b.find(mx,my));
    }

    private static void button(GuiGraphics g, Font f, int x, int y, int w, String key, boolean hot) {
        g.fill(x, y, x + w, y + 16, hot ? SELECT : HEAD);
        var text = word(key).getString();
        int gap = Math.max(2, (w - f.width(text)) / 2);
        label(g, f, text, x + gap, y + 4, w - gap - 1, GOLD);
    }
}

package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile_core.house.HouseData;
import com.cybersicilian.exile_core.house.RoomReading;
import com.cybersicilian.exile_core.ledger.LedgerView;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * The plan on the Home page: one storey of the house from above, north up. Walls in solid ink with their doors and
 * windows, each room in its kind's wash (or shaded by how it scores), every piece of furniture as its symbol
 * ({@code tools/textures/room_icons.py}), and what a room lacks struck through at its middle. Storeys are slabs at the
 * left edge.
 */
final class HomePlan {
    /** What the rooms are coloured by. */
    enum Shade { KIND, QUALITY, AESTHETICS }

    /** Ink washes per room kind, muted to sit on parchment. */
    private static final Map<String, Integer> WASH = Map.ofEntries(
            Map.entry("bedroom", 0xFFCBB7CB), Map.entry("kitchen", 0xFFE2B98E), Map.entry("tavern", 0xFFD9A676),
            Map.entry("workshop", 0xFFB7B9BB), Map.entry("farmhouse", 0xFFBFCF92), Map.entry("storehouse", 0xFFCDB58E),
            Map.entry("shop", 0xFFE2CF82), Map.entry("study", 0xFFA6BBCF), Map.entry("shrine", 0xFFBFCDE2),
            Map.entry("clinic", 0xFFCFE2D3), Map.entry("guardhouse", 0xFFC79A96), Map.entry("town_hall", 0xFFDBC596),
            Map.entry("grave", 0xFFADADA5), Map.entry("tomb", 0xFFA3A39B), Map.entry("command_post", 0xFFC9B0A0),
            Map.entry("market_hall", 0xFFD8C27A), Map.entry("museum", 0xFFB9C7C4));

    /** Furniture categories that share another's symbol; the rest are drawn under their own name or as a plain piece. */
    private static final Map<String, String> SYMBOL = Map.ofEntries(Map.entry("anvil", "workbench"), Map.entry("tool_rack", "workbench"),
            Map.entry("meeting_table", "table"), Map.entry("trading_post", "counter"), Map.entry("town_ledger", "desk"),
            Map.entry("command_post", "desk"), Map.entry("coffin", "grave"), Map.entry("headstone", "grave"),
            Map.entry("tableware", "pot"), Map.entry("trough", "storage"), Map.entry("composter", "storage"),
            Map.entry("carving", "trophy"), Map.entry("photo", "picture"), Map.entry("fish_mount", "trophy"), Map.entry("fossil", "trophy"));
    private static final Set<String> DRAWN = Set.of("bed", "seat", "table", "counter", "stove", "sink", "storage", "shelf", "desk",
            "workbench", "lamp", "pot", "plant", "picture", "rug", "banner", "trophy", "decor", "grave", "toilet");

    private static final int WALL = 0xFF54402C, GLASS = 0xFF9CC4CC, DOOR = 0xFF9C7748, RULE = 0x143A2A1A;
    private static final int QUALITY_INK = 0xFFC0803A, AESTHETICS_INK = 0xFF5C88B8;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    /** Rooms whose floors lie this close are on one storey. */
    private static final int STOREY = 3;
    private static final int TABS = 12, MAX_CELL = 24;

    private HomePlan() {}

    static int wash(String type) { return WASH.getOrDefault(type, PAPER_SHADE); }

    private static int pack(int x, int z) { return (x << 16) | (z & 0xffff); }

    /** Each room's storey, 0 the lowest. */
    private static int[] storeys(List<LedgerView.HomeRoom> rooms) {
        int[] floors = rooms.stream().mapToInt(r -> r.room().bounds()[1]).toArray(), out = new int[floors.length];
        int[] sorted = java.util.Arrays.stream(floors).sorted().distinct().toArray();
        Map<Integer, Integer> storeyOf = new HashMap<>();
        int storey = -1, base = 0;
        for (int f : sorted) {
            if (storey < 0 || f >= base + STOREY) { storey++; base = f; }
            storeyOf.put(f, storey);
        }
        for (int i = 0; i < out.length; i++) out[i] = storeyOf.get(floors[i]);
        return out;
    }

    static void draw(LedgerCtx c, LedgerView.Home h, int x, int y, int areaH, int selected, Shade shade, IntConsumer select) {
        int[] storeys = storeys(h.rooms());
        int shown = storeys[selected], top = java.util.Arrays.stream(storeys).max().orElse(0);
        int areaX = x, areaW = w();
        if (top > 0) {
            tabs(c, h, storeys, shown, top, x, y, areaH, select);
            areaX += TABS;
            areaW -= TABS;
        }
        // the walls stand one cell outside the rooms' bounds
        int cells = Math.max(1, Math.min(MAX_CELL, Math.min(areaW / (h.width() + 2), areaH / (h.depth() + 2))));
        new HomePlan.Sheet(c, h, storeys, shown, cells, areaX + (areaW - cells * (h.width() + 2)) / 2 + cells,
                y + (areaH - cells * (h.depth() + 2)) / 2 + cells).draw(selected, shade, select);
    }

    /** One storey, its cells {@code cell} wide from the house's corner at (ox, oy). */
    private record Sheet(LedgerCtx c, LedgerView.Home h, int[] storeys, int shown, int cell, int ox, int oy) {
        void draw(int selected, Shade shade, IntConsumer select) {
            GuiGraphics g = c.g();
            Map<Integer, Integer> owner = new HashMap<>();
            for (int i = 0; i < storeys.length; i++) {
                if (storeys[i] == shown) for (int p : room(i).plan()) owner.putIfAbsent(p, i);
            }
            walls(g, owner.keySet());
            for (Map.Entry<Integer, Integer> e : owner.entrySet()) {
                int px = px(e.getKey()), py = py(e.getKey());
                g.fill(px, py, px + cell, py + cell, colour(e.getValue(), shade));
                if (cell >= 8) { g.fill(px + cell - 1, py, px + cell, py + cell, RULE); g.fill(px, py + cell - 1, px + cell - 1, py + cell, RULE); }
            }
            for (int i = 0; i < storeys.length; i++) if (storeys[i] == shown) openings(g, owner.keySet(), room(i).reading());
            for (int i = 0; i < storeys.length; i++) if (storeys[i] == shown) pieces(g, room(i).reading());
            int hover = hovered(owner, select);
            outline(g, owner, selected, RED_INK);
            if (hover >= 0 && hover != selected) outline(g, owner, hover, FADED);
            for (int i = 0; i < storeys.length; i++) if (storeys[i] == shown) lacks(g, room(i));
        }

        private HouseData.Room room(int i) { return h.rooms().get(i).room(); }

        private int px(int packed) { return ox + (packed >> 16) * cell; }

        private int py(int packed) { return oy + (short) packed * cell; }

        private int colour(int i, Shade shade) {
            if (shade == Shade.KIND) return wash(room(i).type());
            double most = 1, here = 0;
            for (int k = 0; k < h.rooms().size(); k++) {
                RoomReading r = room(k).reading();
                double v = shade == Shade.QUALITY ? r.quality() : r.aesthetics();
                most = Math.max(most, v);
                if (k == i) here = v;
            }
            return mix(PAPER, shade == Shade.QUALITY ? QUALITY_INK : AESTHETICS_INK, (float) (here / most));
        }

        /** Every cell beside a room that is in none: the wall, solid. */
        private void walls(GuiGraphics g, Set<Integer> inside) {
            Set<Integer> walls = new HashSet<>();
            for (int p : inside) {
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                    int n = pack((p >> 16) + dx, (short) p + dz);
                    if (!inside.contains(n)) walls.add(n);
                }
            }
            for (int p : walls) g.fill(px(p), py(p), px(p) + cell, py(p) + cell, WALL);
        }

        /** A window is glass along its wall; a door a gap in the wall with its leaf across it, brass at the front. */
        private void openings(GuiGraphics g, Set<Integer> inside, RoomReading r) {
            for (int p : r.windows()) along(g, inside, p, GLASS);
            Set<Integer> front = new HashSet<>();
            for (int p : h.frontDoors()) front.add(p);
            for (int p : r.doors()) {
                g.fill(px(p), py(p), px(p) + cell, py(p) + cell, PAPER);
                along(g, inside, p, front.contains(p) ? BRASS : DOOR);
            }
        }

        /** A strip a third of a block thick down the middle of a wall, the way the wall runs. */
        private void along(GuiGraphics g, Set<Integer> inside, int p, int colour) {
            int px = px(p), py = py(p), m = cell / 3, x = p >> 16, z = (short) p;
            boolean across = inside.contains(pack(x, z - 1)) || inside.contains(pack(x, z + 1));
            if (across) g.fill(px, py + m, px + cell, py + cell - m, colour);
            else g.fill(px + m, py, px + cell - m, py + cell, colour);
        }

        /** Rugs first, then what stands on them, one to a cell. */
        private void pieces(GuiGraphics g, RoomReading r) {
            Set<Integer> taken = new HashSet<>();
            for (int i = 0; i < r.pieces().length && i < r.kinds().size(); i++) if (r.kinds().get(i).equals("rug")) piece(g, r.pieces()[i], "rug");
            for (int i = 0; i < r.pieces().length && i < r.kinds().size(); i++) {
                if (!r.kinds().get(i).equals("rug") && taken.add(r.pieces()[i])) piece(g, r.pieces()[i], r.kinds().get(i));
            }
        }

        private void piece(GuiGraphics g, int p, String category) {
            int px = px(p), py = py(p);
            if (cell >= 8) {
                String symbol = SYMBOL.getOrDefault(category, category);
                int size = cell >= 16 ? 16 : cell >= 12 ? 12 : 8, off = (cell - size) / 2;
                g.blitSprite(sprite("plan/" + (DRAWN.contains(symbol) ? symbol : "piece")), px + off, py + off, size, size);
            } else if (cell >= 3) {
                int m = cell / 3;
                g.fill(px + m, py + m, px + cell - m, py + cell - m, category.equals("bed") ? HomePage.BED_RED : INK);
            }
        }

        /** The room under the mouse; clicking it shows it on the right. */
        private int hovered(Map<Integer, Integer> owner, IntConsumer select) {
            int cx = Math.floorDiv(c.mouseX() - ox, cell), cz = Math.floorDiv(c.mouseY() - oy, cell);
            Integer i = owner.get(pack(cx, cz));
            if (i == null) return -1;
            c.hot().add(c.mouseX(), c.mouseY(), 1, 1, () -> select.accept(i), List.of(HomePage.roomName(room(i).type())));
            return i;
        }

        private void outline(GuiGraphics g, Map<Integer, Integer> owner, int i, int colour) {
            for (Map.Entry<Integer, Integer> e : owner.entrySet()) {
                if (e.getValue() != i) continue;
                int p = e.getKey(), px = px(p), py = py(p);
                for (int[] d : SIDES) {
                    Integer n = owner.get(pack((p >> 16) + d[0], (short) p + d[1]));
                    if (n != null && n == i) continue;
                    if (d[0] == 1) g.fill(px + cell - 1, py, px + cell, py + cell, colour);
                    if (d[0] == -1) g.fill(px, py, px + 1, py + cell, colour);
                    if (d[1] == 1) g.fill(px, py + cell - 1, px + cell, py + cell, colour);
                    if (d[1] == -1) g.fill(px, py, px + cell, py + 1, colour);
                }
            }
        }

        /** What a room lacks, sketched at its middle. */
        private void lacks(GuiGraphics g, HouseData.Room r) {
            if (r.problems().isEmpty() || r.plan().length == 0) return;
            long sx = 0, sz = 0;
            for (int p : r.plan()) { sx += p >> 16; sz += (short) p; }
            int n = r.problems().size(), size = cell >= 8 ? 16 : 8;
            int mx = ox + (int) (sx * cell / r.plan().length) + cell / 2, mz = oy + (int) (sz * cell / r.plan().length) + cell / 2;
            for (int k = 0; k < n; k++) HomePage.lack(g, r.problems().get(k), mx - n * (size + 1) / 2 + k * (size + 1), mz - size / 2, size);
        }
    }

    /** The storeys as slabs, the lowest at the foot; clicking one shows its best room. */
    private static void tabs(LedgerCtx c, LedgerView.Home h, int[] storeys, int shown, int top, int x, int y, int areaH, IntConsumer select) {
        int step = 7, foot = y + areaH / 2 + (top + 1) * step / 2;
        for (int s = 0; s <= top; s++) {
            int sy = foot - (s + 1) * step, best = -1;
            for (int i = 0; i < storeys.length; i++) {
                if (storeys[i] == s && (best < 0 || h.rooms().get(i).room().score() > h.rooms().get(best).room().score())) best = i;
            }
            c.g().fill(x, sy, x + 8, sy + 5, INK);
            c.g().fill(x + 1, sy + 1, x + 7, sy + 4, s == shown ? BRASS : PAPER_SHADE);
            final int go = best;
            c.hot().add(x, sy - 1, TABS - 2, step, () -> select.accept(go), List.<Component>of(tr("storey", s + 1, top + 1)));
        }
    }

    /** A north arrow: up is north on every plan. */
    static void north(GuiGraphics g, int x, int y) {
        for (int i = 0; i < 3; i++) g.fill(x + 2 - i, y + i, x + 3 + i, y + i + 1, FADED);
        g.fill(x + 2, y + 3, x + 3, y + 8, FADED);
    }

    private static int mix(int a, int b, float f) {
        int out = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int ca = a >> shift & 0xFF, cb = b >> shift & 0xFF;
            out = out << 8 | Math.round(ca + (cb - ca) * Math.max(0, Math.min(1, f)));
        }
        return out;
    }
}

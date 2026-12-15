package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import com.cybersicilian.exile.rules.RoomFloors;
import com.cybersicilian.exile_core.house.HouseData;
import com.cybersicilian.exile_core.house.RoomReading;
import com.cybersicilian.exile_core.ledger.LedgerView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * The plan on the Home page: one storey of the house from above, north up. Walls in solid ink with their doors and
 * windows, each room in its kind's wash (or shaded by how it scores), every piece of furniture as its symbol
 * ({@code tools/textures/room_icons.py}), and what a room lacks struck through at its middle. Storeys are slabs at the
 * left edge. A floor over or under its storey's own is paler or darker, edged, and marked with how far; stairs have
 * treads and a point the way up, ladders rungs, and a hall's upper half is crossed where it is open to below.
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
            Map.entry("market_hall", 0xFFD8C27A), Map.entry("museum", 0xFFB9C7C4),
            // The rooms named for systems that judge them, and the home rooms (2026-12-09).
            Map.entry("smithy", 0xFFA9A4A0), Map.entry("joinery", 0xFFC6AE8C), Map.entry("apothecary", 0xFFB5CBA6),
            Map.entry("laboratory", 0xFFB0C2C6), Map.entry("weaving_room", 0xFFD8BFC9), Map.entry("greenhouse", 0xFFAFD39A),
            Map.entry("clean_room", 0xFFDCE3E6), Map.entry("apiary", 0xFFE6CC7A), Map.entry("cold_store", 0xFFB8CCDA),
            Map.entry("dining_room", 0xFFDDB89A), Map.entry("library", 0xFF9FB0C9), Map.entry("bathroom", 0xFFB9D6DC),
            Map.entry("stable", 0xFFC9B48C), Map.entry("mine", 0xFF9C9690),
            // The long list (2026-12-10, Exile Commons' room_types.json).
            Map.entry("bunkroom", 0xFFC4B4C8), Map.entry("parlour", 0xFFD9C3A8), Map.entry("dressing_room", 0xFFD6BFD0),
            Map.entry("pantry", 0xFFDDC49A), Map.entry("kiln_house", 0xFFC9A08A), Map.entry("smeltery", 0xFFB59A8C),
            Map.entry("sawmill", 0xFFC8B08A), Map.entry("masonry", 0xFFB4B2AC), Map.entry("stamp_mill", 0xFFA8A39C),
            Map.entry("gristmill", 0xFFD6C79A), Map.entry("fletchery", 0xFFC2B994), Map.entry("glassworks", 0xFFC4D6D8),
            Map.entry("brewhouse", 0xFFCFA97C), Map.entry("smokehouse", 0xFFB89A84), Map.entry("saltery", 0xFFD8D6CC),
            Map.entry("darkroom", 0xFF9A8E94), Map.entry("map_room", 0xFFC9C2A0), Map.entry("drafting_room", 0xFFA9BCC8),
            Map.entry("observatory", 0xFF9EA8C8), Map.entry("ritual_chamber", 0xFFB3A8CC), Map.entry("engine_house", 0xFFAFA59A),
            Map.entry("factory_floor", 0xFFA4A8AC), Map.entry("computer_room", 0xFFA8BDB4), Map.entry("armoury", 0xFFBC9C98),
            Map.entry("barracks", 0xFFC4A49C), Map.entry("schoolhouse", 0xFFCDC3A0), Map.entry("post_house", 0xFFD2C08E),
            Map.entry("toll_house", 0xFFC9B796), Map.entry("well_house", 0xFFA9C4D2), Map.entry("feast_hall", 0xFFE0B993),
            Map.entry("music_room", 0xFFC7B0C9), Map.entry("dance_hall", 0xFFD4B4D4), Map.entry("gallery", 0xFFD8CDB4),
            Map.entry("menagerie", 0xFFB8CBA8), Map.entry("terrarium", 0xFFA8C9A0), Map.entry("strongroom", 0xFFA9A6A0), Map.entry("tackle_room", 0xFFAFC6C4),
            Map.entry("chapel", 0xFFC6D0E2), Map.entry("ossuary", 0xFFA49C9C), Map.entry("mortuary", 0xFFB0ACA8),
            Map.entry("granary", 0xFFD9C88E), Map.entry("tool_shed", 0xFFBDB2A2), Map.entry("drive_room", 0xFFA6B0C0),
            Map.entry("hayloft", 0xFFD9CC8C), Map.entry("potting_shed", 0xFFB9CF9E),
            Map.entry("bakery", 0xFFE2C79C), Map.entry("tannery", 0xFFB9987A), Map.entry("dye_works", 0xFFA9B4D6),
            Map.entry("bathhouse", 0xFFA6CDD8), Map.entry("prayer_hall", 0xFFD8CFB8), Map.entry("prison_block", 0xFF9E9A98),
            Map.entry("bell_tower", 0xFFD6C68E), Map.entry("scriptorium", 0xFFD2C4A6), Map.entry("press_house", 0xFFC9B0A8),
            Map.entry("mess_hall", 0xFFD9B48C), Map.entry("fishers_hut", 0xFFA4BFC9), Map.entry("quay_house", 0xFF8FA9B8), Map.entry("archive", 0xFFCFC0A0));

    /** Furniture categories that share another's symbol; the rest are drawn under their own name or as a plain piece. */
    private static final Map<String, String> SYMBOL = Map.ofEntries(Map.entry("anvil", "workbench"), Map.entry("tool_rack", "workbench"),
            Map.entry("meeting_table", "table"), Map.entry("trading_post", "counter"), Map.entry("town_ledger", "desk"),
            Map.entry("command_post", "desk"), Map.entry("coffin", "grave"), Map.entry("headstone", "grave"),
            Map.entry("tableware", "pot"), Map.entry("trough", "storage"), Map.entry("composter", "storage"),
            Map.entry("carving", "trophy"), Map.entry("photo", "picture"), Map.entry("fish_mount", "trophy"), Map.entry("fossil", "trophy"),
            Map.entry("wardrobe", "storage"), Map.entry("food_storage", "storage"), Map.entry("barrel", "storage"),
            Map.entry("crate", "storage"), Map.entry("bar", "counter"), Map.entry("register", "counter"), Map.entry("display", "shelf"),
            Map.entry("flask_shelf", "shelf"), Map.entry("altar", "table"), Map.entry("basin", "sink"),
            Map.entry("weapon_rack", "workbench"), Map.entry("armor_stand", "trophy"), Map.entry("candle", "lamp"));
    private static final Set<String> DRAWN = Set.of("bed", "seat", "table", "counter", "stove", "sink", "storage", "shelf", "desk",
            "workbench", "lamp", "pot", "plant", "picture", "rug", "banner", "trophy", "decor", "grave", "toilet");

    private static final int WALL = 0xFF54402C, GLASS = 0xFF9CC4CC, DOOR = 0xFF9C7748, RULE = 0x143A2A1A;
    private static final int QUALITY_INK = 0xFFC0803A, AESTHETICS_INK = 0xFF5C88B8;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int TABS = 12, MAX_CELL = 24;

    private HomePlan() {}

    static int wash(String type) { return WASH.getOrDefault(type, PAPER_SHADE); }

    private static int pack(int x, int z) { return (x << 16) | (z & 0xffff); }

    /** The storey shown, kept as the selected room is; the room's own when it has no floor on the one shown. */
    private static int shown = -1;
    private static int followed = -1;

    static int shown(HomeLevels levels, int selected) {
        if (shown < 0 || shown > levels.top() || selected != followed && !levels.on(selected, shown)) shown = levels.home(selected);
        followed = selected;
        return shown;
    }

    static void draw(LedgerCtx c, LedgerView.Home h, int x, int y, int areaH, int selected, Shade shade, IntConsumer select) {
        HomeLevels levels = HomeLevels.of(h);
        int storey = shown(levels, selected), areaX = x, areaW = w();
        if (levels.top() > 0) {
            tabs(c, h, levels, storey, selected, x, y, areaH, select);
            areaX += TABS;
            areaW -= TABS;
        }
        // the walls stand one cell outside the rooms' bounds
        int cells = Math.max(1, Math.min(MAX_CELL, Math.min(areaW / (h.width() + 2), areaH / (h.depth() + 2))));
        new HomePlan.Sheet(c, h, levels, storey, cells, areaX + (areaW - cells * (h.width() + 2)) / 2 + cells,
                y + (areaH - cells * (h.depth() + 2)) / 2 + cells).draw(selected, shade, select);
    }

    /** One storey, its cells {@code cell} wide from the house's corner at (ox, oy). */
    private record Sheet(LedgerCtx c, LedgerView.Home h, HomeLevels levels, int shown, int cell, int ox, int oy) {
        void draw(int selected, Shade shade, IntConsumer select) {
            GuiGraphics g = c.g();
            HomeLevels.Sheet sheet = levels.sheet(shown);
            Map<Integer, Integer> owner = new HashMap<>(sheet.open());
            sheet.floors().forEach((p, f) -> owner.put(p, f.room()));
            walls(g, owner.keySet());
            for (Map.Entry<Integer, Integer> e : owner.entrySet()) {
                int px = px(e.getKey()), py = py(e.getKey());
                HomeLevels.Cell f = sheet.floors().get(e.getKey());
                g.fill(px, py, px + cell, py + cell, f == null ? PAPER : raised(colour(e.getValue(), shade), off(f)));
                if (cell >= 8 && f != null) { g.fill(px + cell - 1, py, px + cell, py + cell, RULE); g.fill(px, py + cell - 1, px + cell - 1, py + cell, RULE); }
            }
            for (int p : sheet.open().keySet()) open(g, p);
            steps(g, sheet);
            for (int i = 0; i < h.rooms().size(); i++) openings(g, owner.keySet(), room(i).reading());
            for (int i = 0; i < h.rooms().size(); i++) pieces(g, room(i).reading());
            marks(g, sheet);
            int hover = hovered(owner, select);
            outline(g, owner, selected, RED_INK);
            if (hover >= 0 && hover != selected) outline(g, owner, hover, FADED);
            for (int i = 0; i < h.rooms().size(); i++) if (levels.home(i) == shown) lacks(g, room(i));
        }

        // ---- Levels ----

        /** How far over or under the storey's own floor, in half blocks. */
        private int off(HomeLevels.Cell f) { return f.kind().stairs() ? 0 : f.height() - levels.storeys.mains()[shown]; }

        private static int raised(int colour, int off) {
            return off > 0 ? mix(colour, 0xFFFFFFFF, Math.min(0.5f, 0.12f * off)) : mix(colour, WALL, Math.min(0.4f, -0.1f * off));
        }

        /** Open to the storey below: a stroke across each cell. */
        private void open(GuiGraphics g, int p) {
            for (int k = 0; k < cell; k += 2) g.fill(px(p) + k, py(p) + cell - 1 - k, px(p) + k + 1, py(p) + cell - k, FADED);
        }

        /** The edge of every change of level, then the treads of the stairs and the rungs of the ladders. */
        private void steps(GuiGraphics g, HomeLevels.Sheet sheet) {
            for (Map.Entry<Integer, HomeLevels.Cell> e : sheet.floors().entrySet()) {
                int p = e.getKey(), px = px(p), py = py(p);
                HomeLevels.Cell f = e.getValue(), east = sheet.floors().get(pack((p >> 16) + 1, (short) p)), south = sheet.floors().get(pack(p >> 16, (short) p + 1));
                if (edge(f, east)) g.fill(px + cell - 1, py, px + cell, py + cell, INK);
                if (edge(f, south)) g.fill(px, py + cell - 1, px + cell, py + cell, INK);
                if (f.kind().stairs()) treads(g, f.kind(), px, py);
            }
            for (int p : sheet.ladders()) {
                int px = px(p), py = py(p), m = Math.max(1, cell / 4);
                g.fill(px + m, py + 1, px + m + 1, py + cell - 1, INK);
                g.fill(px + cell - m - 1, py + 1, px + cell - m, py + cell - 1, INK);
                for (int k = 2; k < cell - 1; k += 3) g.fill(px + m, py + k, px + cell - m, py + k + 1, INK);
            }
        }

        private static boolean edge(HomeLevels.Cell a, HomeLevels.Cell b) {
            return b != null && a.height() != b.height() && !a.kind().stairs() && !b.kind().stairs();
        }

        /** Three treads across the way they rise, and a point at the top. */
        private void treads(GuiGraphics g, RoomFloors.Kind way, int px, int py) {
            boolean ew = way == RoomFloors.Kind.EAST || way == RoomFloors.Kind.WEST;
            for (int k = 0; k < 3; k++) {
                int at = (2 * k + 1) * cell / 6;
                if (ew) g.fill(px + at, py + 1, px + at + 1, py + cell - 1, FADED);
                else g.fill(px + 1, py + at, px + cell - 1, py + at + 1, FADED);
            }
            if (cell < 8) return;
            int mid = cell / 2;
            for (int k = 0; k < 3; k++) {
                switch (way) {
                    case EAST -> g.fill(px + cell - 2 - k, py + mid - k, px + cell - 1 - k, py + mid + k + 1, INK);
                    case WEST -> g.fill(px + 1 + k, py + mid - k, px + 2 + k, py + mid + k + 1, INK);
                    case SOUTH -> g.fill(px + mid - k, py + cell - 2 - k, px + mid + k + 1, py + cell - 1 - k, INK);
                    default -> g.fill(px + mid - k, py + 1 + k, px + mid + k + 1, py + 2 + k, INK);
                }
            }
        }

        /** Each part level's height at its middle, as a surveyor marks it: +1, −½. */
        private void marks(GuiGraphics g, HomeLevels.Sheet sheet) {
            if (cell < 8) return;
            Set<Integer> seen = new HashSet<>();
            for (Map.Entry<Integer, HomeLevels.Cell> e : sheet.floors().entrySet()) {
                int off = off(e.getValue());
                if (off == 0 || !seen.add(e.getKey())) continue;
                List<Integer> part = new ArrayList<>(List.of(e.getKey()));
                long sx = 0, sz = 0;
                for (int k = 0; k < part.size(); k++) {
                    int p = part.get(k);
                    sx += p >> 16;
                    sz += (short) p;
                    for (int[] d : SIDES) {
                        int n = pack((p >> 16) + d[0], (short) p + d[1]);
                        HomeLevels.Cell f = sheet.floors().get(n);
                        if (f != null && f.room() == e.getValue().room() && off(f) == off && seen.add(n)) part.add(n);
                    }
                }
                String mark = level(off);
                int mx = ox + (int) (sx * cell / part.size()) + cell / 2, mz = oy + (int) (sz * cell / part.size()) + cell / 2, half = c.font().width(mark) / 2;
                g.fill(mx - half - 1, mz - 5, mx + half + 2, mz + 5, PAPER);
                g.drawString(c.font(), mark, mx - half, mz - 4, INK, false);
            }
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
            for (int k = 0; k < r.windows().length; k++) if (here(r.windowY(), k)) along(g, inside, r.windows()[k], GLASS);
            Set<Integer> front = new HashSet<>();
            for (int p : h.frontDoors()) front.add(p);
            for (int k = 0; k < r.doors().length; k++) {
                if (!here(r.doorY(), k)) continue;
                int p = r.doors()[k];
                if (inside.contains(p)) { hatch(g, px(p), py(p)); continue; }
                g.fill(px(p), py(p), px(p) + cell, py(p) + cell, PAPER);
                along(g, inside, p, front.contains(p) ? BRASS : DOOR);
            }
        }

        /** Whether the thing at {@code y[k]} stands on the storey shown. */
        private boolean here(int[] y, int k) { return k < y.length ? levels.at(y[k]) == shown : shown == 0; }

        /** A trapdoor in the floor: a square in the cell, crossed. */
        private void hatch(GuiGraphics g, int px, int py) {
            g.fill(px + 1, py + 1, px + cell - 1, py + cell - 1, DOOR);
            g.fill(px + 2, py + 2, px + cell - 2, py + cell - 2, PAPER);
            for (int k = 2; k < cell - 2; k++) { g.fill(px + k, py + k, px + k + 1, py + k + 1, DOOR); g.fill(px + k, py + cell - 1 - k, px + k + 1, py + cell - k, DOOR); }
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
            for (int i = 0; i < r.pieces().length && i < r.kinds().size(); i++) if (here(r.pieceY(), i) && r.kinds().get(i).equals("rug")) piece(g, r.pieces()[i], "rug");
            for (int i = 0; i < r.pieces().length && i < r.kinds().size(); i++) {
                if (here(r.pieceY(), i) && !r.kinds().get(i).equals("rug") && taken.add(r.pieces()[i])) piece(g, r.pieces()[i], r.kinds().get(i));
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
            c.hot().add(c.mouseX(), c.mouseY(), 1, 1, () -> select.accept(i), tip(i, levels.sheet(shown).floors().get(pack(cx, cz))));
            return i;
        }

        private List<Component> tip(int i, HomeLevels.Cell f) {
            Component name = HomePage.roomName(room(i).type());
            int off = f == null ? 0 : off(f);
            return off == 0 ? List.of(name) : List.of(name, tr(off > 0 ? "floor_raised" : "floor_sunk", level(Math.abs(off)).substring(1)).copy().withStyle(ChatFormatting.GRAY));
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

    /** Half blocks as a level: +1, +1½, −½. */
    static String level(int half) {
        int whole = Math.abs(half) / 2;
        return (half < 0 ? "−" : "+") + (whole > 0 ? whole : "") + (half % 2 != 0 ? "½" : "");
    }

    /** The storeys as slabs, the lowest at the foot; clicking one shows it, and its best room when the one shown isn't on it. */
    private static void tabs(LedgerCtx c, LedgerView.Home h, HomeLevels levels, int storey, int selected, int x, int y, int areaH, IntConsumer select) {
        int top = levels.top(), step = 7, foot = y + areaH / 2 + (top + 1) * step / 2;
        for (int s = 0; s <= top; s++) {
            int sy = foot - (s + 1) * step, best = levels.on(selected, s) ? selected : -1;
            for (int i = 0; i < h.rooms().size() && best != selected; i++) {
                if (levels.on(i, s) && (best < 0 || h.rooms().get(i).room().score() > h.rooms().get(best).room().score())) best = i;
            }
            c.g().fill(x, sy, x + 8, sy + 5, INK);
            c.g().fill(x + 1, sy + 1, x + 7, sy + 4, s == storey ? BRASS : PAPER_SHADE);
            final int go = best < 0 ? selected : best, to = s;
            c.hot().add(x, sy - 1, TABS - 2, step, () -> {
                select.accept(go);
                shown = to;
                followed = go;
            }, List.<Component>of(tr("storey", s + 1, top + 1)));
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

package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.net.DistrictNetwork;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The district tray (docs/plans/districts.md § 4, #2442): K lays a wooden tray with one peg per kind, each its tint
 * and initial, and a width peg for roads. Pick a kind and drag a box on the ground to paint it; over a district of the
 * same kind it grows. Shift-drag erases. A road is clicked point by point and ends on a double-click (or Enter). While
 * the tray is out (or, with it closed, while T shows the town edge), each district's edge is drawn in its tint with its
 * name at its middle, and a table on the left lists them (name, kind, cells); a row's click flies the camera there.
 */
final class DistrictTray {
    private static final int CELL = 20, PAD = 3, NONE = -1, ROW = 11, TABLE_W = 150, MAX_EDGES = 6000;
    private static final int WOOD = 0xE0402A18, PARCHMENT = 0xF0E8D8B0, PICKED = 0xFFFFD27F, INK = 0xFF3A2A18, ERASE = 0xE0FF5555;
    private static final DistrictKind[] KINDS = DistrictKind.values();

    /** The town's districts, as the server last sent them. */
    private static List<Shown> book = List.of();
    private static java.util.UUID town = new java.util.UUID(0, 0);

    static java.util.UUID town() { return town; }

    record Shown(DistrictNetwork.View view, DistrictKind kind, Cells cells, int[] middle) {}

    /** The town's districts, as the roster's Districts tab lists them. */
    static List<Shown> book() {
        return book;
    }

    /** Flies the camera to a district's middle. */
    static void fly(Shown d) {
        int[] m = d.middle();
        Minecraft mc = Minecraft.getInstance();
        int gy = mc.level == null ? 64 : mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, m[0], m[1]);
        TacticalView.lookAt(new Vec3(m[0] + 0.5, gy, m[1] + 0.5));
    }

    static void received(DistrictNetwork.Book msg) {
        List<Shown> out = new ArrayList<>();
        for (DistrictNetwork.View v : msg.districts()) {
            DistrictKind.of(v.kind()).ifPresent(k -> {
                Cells c = Cells.unpack(v.cells());
                out.add(new Shown(v, k, c, c.middle()));
            });
        }
        town = msg.town();
        book = List.copyOf(out);
    }

    private final TacticalScreen screen;
    boolean open;
    @Nullable DistrictKind picked;
    int width = Districts.NARROW;
    @Nullable private BlockPos dragFrom;
    private boolean erasing;
    private final List<BlockPos> road = new ArrayList<>();
    private long lastClick;

    DistrictTray(TacticalScreen screen) {
        this.screen = screen;
    }

    /** With the tray out and no peg picked, whether {@code pos} is district ground: a right-click there hires hands (#2465). */
    boolean hires(BlockPos pos) {
        if (!open || picked != null) return false;
        for (Shown s : book) if (s.kind() != DistrictKind.STOCKPILE && s.cells().contains(pos.getX(), pos.getZ())) return true;
        return false;
    }

    private boolean fromJobs;

    void forJob(DistrictKind kind) {
        screen.tool(GLFW.GLFW_KEY_K);
        picked = kind;
        fromJobs = true;
        screen.toast(Component.translatable("city.exile_command.draw_job",
                Component.translatable("district.exile_command." + kind.id())));
    }

    private void putDown() {
        boolean back = fromJobs;
        drop();
        if (back) screen.townPage.afterPlan(true);
    }

    void drop() {
        fromJobs = false;
        picked = null;
        dragFrom = null;
        road.clear();
    }

    boolean key(int key) {
        if (key == GLFW.GLFW_KEY_K) {
            screen.tool(GLFW.GLFW_KEY_K);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER && picked == DistrictKind.ROAD && !road.isEmpty()) {
            sendRoad();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && (picked != null || fromJobs)) {
            putDown();
            return true;
        }
        return false;
    }

    boolean click(double x, double y, int button) {
        if (!open) return false;
        int peg = pegAt(x, y);
        if (peg != NONE) {
            if (peg == KINDS.length) width = width == Districts.NARROW ? Districts.WIDE : Districts.NARROW;
            else if (button == 0) {
                picked = KINDS[peg] == picked ? null : KINDS[peg];
                road.clear();
                screen.input.armed = null;
                screen.plans.drop();
            }
            return true;
        }
        int row = rowAt(x, y);
        if (row != NONE) {
            fly(book.get(row));
            return true;
        }
        if (picked == null || button != 0) return false;
        BlockPos at = screen.input.groundAt(x, y);
        if (at == null) return true;
        if (picked == DistrictKind.ROAD && !Screen.hasShiftDown()) {
            long now = System.currentTimeMillis();
            road.add(at);
            if (now - lastClick < 300 && road.size() > 1) sendRoad();
            lastClick = now;
            return true;
        }
        dragFrom = at;
        erasing = Screen.hasShiftDown();
        return true;
    }

    boolean released(double x, double y, int button) {
        if (button == 0 && dragFrom != null) {
            BlockPos to = screen.input.groundAt(x, y);
            if (to == null) to = dragFrom;
            if (picked != null && Minecraft.getInstance().getConnection() != null) {
                PacketDistributor.sendToServer(new DistrictNetwork.Paint(picked.id(), dragFrom, to, erasing));
                screen.mark(Vec3.atBottomCenterOf(to).add(0, 0.05, 0), erasing ? ERASE : 0xFF000000 | picked.rgb);
            }
            dragFrom = null;
            return true;
        }
        if (button == 1 && picked != null && !screen.input.turned()) {
            putDown();
            return true;
        }
        return false;
    }

    boolean contains(double x, double y) {
        return open && (pegAt(x, y) != NONE || rowAt(x, y) != NONE);
    }

    private void sendRoad() {
        if (Minecraft.getInstance().getConnection() != null && !road.isEmpty()) {
            PacketDistributor.sendToServer(new DistrictNetwork.Road(List.copyOf(road), width));
        }
        road.clear();
    }

    // --- drawing ---

    void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        if (!open) {
            if (TerritoryLayer.shown() || screen.townPage.zoning()) edges(g, font);       // T shows the district layer with the town edge (#2463)
            return;
        }
        edges(g, font);
        if (picked != null && dragFrom != null) {
            BlockPos to = screen.input.groundAt(mouseX, mouseY);
            if (to != null) outline(g, dragFrom, to, erasing ? ERASE : 0xFF000000 | picked.rgb);
        }
        for (int i = 1; i < road.size(); i++) {
            Draw.path(g, screen.width, screen.height, top(road.get(i - 1)), top(road.get(i)), 0xFF000000 | DistrictKind.ROAD.rgb);
        }
        if (picked != null) {
            String key = Screen.hasShiftDown() ? "screen.exile_command.district_erase"
                    : picked == DistrictKind.ROAD ? "screen.exile_command.district_road" : "screen.exile_command.district_hint";
            g.drawCenteredString(font, Component.translatable(key, Component.translatable(kindKey(picked)), width),
                    screen.width / 2, screen.height / 2 + 12, PICKED);
        }
        tray(g, font, mouseX, mouseY);
        table(g, font, mouseX, mouseY);
    }

    /** Each district's border, in its tint, standing on the ground; its name at its middle. */
    private void edges(GuiGraphics g, Font font) {
        int w = screen.width, h = screen.height, drawn = 0;
        var anchors = new ArrayList<Anchor>();
        for (Shown d : book) {
            boolean focus = screen.townPage.zoneSelected(d.view().id());
            int color = focus ? TownInk.GOLD : d.view().priority() == 0 ? TownInk.DIM : 0xFF000000 | d.kind().rgb;
            int[] n = {drawn};
            d.cells().forEach((x, z) -> {
                if (n[0] >= MAX_EDGES) return;
                Vec3 base = top(new BlockPos(x, 0, z));
                if (!d.cells().contains(x, z - 1)) { Draw.path(g, w, h, base, base.add(1, 0, 0), color); n[0]++; }
                if (!d.cells().contains(x, z + 1)) { Draw.path(g, w, h, base.add(0, 0, 1), base.add(1, 0, 1), color); n[0]++; }
                if (!d.cells().contains(x - 1, z)) { Draw.path(g, w, h, base, base.add(0, 0, 1), color); n[0]++; }
                if (!d.cells().contains(x + 1, z)) { Draw.path(g, w, h, base.add(1, 0, 0), base.add(1, 0, 1), color); n[0]++; }
            });
            drawn = n[0];
            double[] p = TacticalView.project(top(new BlockPos(d.middle()[0], 0, d.middle()[1])).add(0.5, 1.5, 0.5), w, h);
            if (p != null) anchors.add(new Anchor(d, (int) p[0], (int) p[1], focus, color));
        }
        var captions = new MapCaptions(w, h);
        captions.reserve(0, 0, w, TownGrid.TOP);
        captions.reserve(0, h - (open ? 34 : 23), w, 34);
        screen.townPage.reserve(captions);
        if (open) captions.reserve(4, 40, TABLE_W, ROW * (book.size() + 1) + 2);
        anchors.sort(java.util.Comparator.comparingInt(Anchor::order).thenComparingInt(a -> a.d.view().id()));
        var placed = new ArrayList<Caption>();
        for (var a : anchors) {
            int rank = a.d.view().priority();
            String before = rank == 0 ? "Ⅱ " : rank > 0 && screen.townPage.zoning() ? rank + " " : "";
            String text = font.plainSubstrByWidth(before + a.d.view().name(), Math.min(150, w / 3));
            captions.at(a.x, a.y, font.width(text) + 23, 16).ifPresent(b -> placed.add(new Caption(a, b, text)));
        }
        // Draw connectors first, so they can never strike through another name.
        for (var c : placed) {
            if (c.b.mid() != c.a.y) {
                int x = c.a.x, y = c.a.y;
                g.fill(x, Math.min(y, c.b.mid()), x + 1, Math.max(y, c.b.mid()) + 1, c.a.color);
                g.fill(x - 1, y - 1, x + 2, y + 2, c.a.color);
            }
        }
        for (var c : placed) {
            var b = c.b;
            int x = b.x(), y = b.y();
            g.fill(x, y, x + b.w(), y + b.h(), c.a.focus ? TownInk.SELECT : 0xE5120D0A);
            g.fill(x, y, x + 2, y + b.h(), c.a.color);
            if (c.a.focus) g.renderOutline(x, y, b.w(), b.h(), TownInk.GOLD);
            TownInk.icon(g, ZonesTab.iconFor(c.a.d.kind()), x + 10, b.mid());
            g.drawString(font, c.text, x + 19, b.mid() - 4, c.a.focus ? TownInk.GOLD : TownInk.INK, false);
        }
    }

    private record Anchor(Shown d, int x, int y, boolean focus, int color) {
        int order() { return focus ? 0 : d.view().priority() == 0 ? 1 : 2; }
    }
    private record Caption(Anchor a, MapCaptions.Bounds b, String text) {}

    /** The ground's top at a column, a little above it, as the client sees it. */
    private static Vec3 top(BlockPos column) {
        Minecraft mc = Minecraft.getInstance();
        int y = mc.level == null ? 64 : mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
        return new Vec3(column.getX(), y + 0.05, column.getZ());
    }

    private void outline(GuiGraphics g, BlockPos a, BlockPos b, int color) {
        int x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX()) + 1;
        int z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ()) + 1;
        double y = top(a).y;
        Vec3[] c = {new Vec3(x0, y, z0), new Vec3(x1, y, z0), new Vec3(x1, y, z1), new Vec3(x0, y, z1)};
        for (int i = 0; i < 4; i++) Draw.path(g, screen.width, screen.height, c[i], c[(i + 1) % 4], color);
    }

    // --- the tray and the table ---

    private int trayX() {
        return (screen.width - (KINDS.length + 1) * CELL) / 2 - PAD;
    }

    private int trayY() {
        return screen.height - CELL - PAD * 2 - 6;
    }

    /** A kind's peg (its index), the width peg ({@code KINDS.length}), or {@link #NONE}. */
    private int pegAt(double x, double y) {
        int x0 = trayX() + PAD, y0 = trayY() + PAD;
        if (y < y0 || y >= y0 + CELL || x < x0 || x >= x0 + (KINDS.length + 1) * CELL) return NONE;
        return (int) ((x - x0) / CELL);
    }

    private void tray(GuiGraphics g, Font font, int mouseX, int mouseY) {
        int x0 = trayX(), y0 = trayY(), cells = KINDS.length + 1;
        g.fill(x0, y0, x0 + cells * CELL + PAD * 2, y0 + CELL + PAD * 2, WOOD);
        for (int i = 0; i < KINDS.length; i++) {
            int cx = x0 + PAD + i * CELL, cy = y0 + PAD;
            g.fill(cx + 1, cy + 1, cx + CELL - 1, cy + CELL - 1, KINDS[i] == picked ? PICKED : PARCHMENT);
            g.fill(cx + 2, cy + 2, cx + CELL - 2, cy + CELL - 2, TownInk.BED);
            TownInk.icon(g, ZonesTab.iconFor(KINDS[i]), cx + CELL / 2, cy + 9);
            g.fill(cx + 2, cy + CELL - 4, cx + CELL - 2, cy + CELL - 2, 0xFF000000 | KINDS[i].rgb);
        }
        int px = x0 + PAD + KINDS.length * CELL, py = y0 + PAD;
        g.fill(px + 1, py + 1, px + CELL - 1, py + CELL - 1, PARCHMENT);
        g.drawString(font, Integer.toString(width), px + 7, py + 6, INK, false);
        int peg = pegAt(mouseX, mouseY);
        if (peg == KINDS.length) {
            g.renderComponentTooltip(font, List.of(Component.translatable("screen.exile_command.district_width", width)), mouseX, mouseY);
        } else if (peg != NONE) {
            g.renderComponentTooltip(font, List.of(Component.translatable(kindKey(KINDS[peg])),
                    Component.translatable("screen.exile_command.district_verb." + KINDS[peg].id())), mouseX, mouseY);
        }
    }

    private int rowAt(double x, double y) {
        int top = 40;
        if (x < 4 || x >= 4 + TABLE_W || y < top + ROW) return NONE;
        int row = (int) ((y - top - ROW) / ROW);
        return row < book.size() ? row : NONE;
    }

    private void table(GuiGraphics g, Font font, int mouseX, int mouseY) {
        int top = 40, x = 4;
        g.fill(x, top, x + TABLE_W, top + ROW * (book.size() + 1) + 2, WOOD);
        g.drawString(font, Component.translatable("screen.exile_command.districts", book.size()), x + 3, top + 2, PICKED, false);
        int hovered = rowAt(mouseX, mouseY);
        for (int i = 0; i < book.size(); i++) {
            Shown d = book.get(i);
            int y = top + ROW * (i + 1) + 1;
            if (i == hovered) g.fill(x + 1, y, x + TABLE_W - 1, y + ROW, 0x40FFFFFF);
            g.fill(x + 3, y + 2, x + 9, y + 8, 0xFF000000 | d.kind().rgb);
            g.drawString(font, font.plainSubstrByWidth(d.view().name(), TABLE_W - 50), x + 12, y + 1, 0xFFEEDDBB, false);
            g.drawString(font, Integer.toString(d.cells().size()), x + TABLE_W - 30, y + 1, 0xFFBBAA88, false);
        }
    }

    static String kindKey(DistrictKind k) {
        return "district.exile_command." + k.id();
    }
}

package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.work.WorkPriority;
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

/** The K tray. Drag to paint, hold Shift to erase and click waypoints to lay a road.
 * A row and its map boundary share a seal. Hover to inspect, click to locate. */
final class DistrictTray {
    private static final int CELL = 20, PAD = 3, NONE = -1, ROW = 11, TABLE_W = 150, TOP = 40;
    private static final int WOOD = 0xE0402A18, PARCHMENT = 0xF0E8D8B0, PICKED = 0xFFFFD27F, INK = 0xFF3A2A18, ERASE = 0xE0FF5555;
    private static final DistrictKind[] KINDS = DistrictKind.values();

    /** The town's districts, as the server last sent them. */
    private static List<Shown> book = List.of();
    private static java.util.UUID town = new java.util.UUID(0, 0);

    static java.util.UUID town() { return town; }

    record Shown(DistrictNetwork.View view, DistrictKind kind, ZoneShape plot) implements ZoneDraft.Area {
        public Cells cells() { return plot.cells(); }
        int[] middle() { return plot.anchor(); }
        ZoneMark mark() { return plot.mark(); }
    }

    /** The town's districts, as the roster's Districts tab lists them. */
    static List<Shown> book() {
        return book;
    }

    /** Roads can overlap a working area. Prefer the latter when pointing at the ground. */
    static int plotAt(@Nullable BlockPos hit) {
        if (hit == null) return NONE;
        int road = NONE;
        for (int i = 0; i < book.size(); i++) {
            var d = book.get(i);
            if (!d.cells().contains(hit.getX(), hit.getZ())) continue;
            if (!d.kind().crosses()) return i;
            road = i;
        }
        return road;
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
        var plots = new ArrayList<ZoneShape>();
        for (DistrictNetwork.View v : msg.districts()) {
            DistrictKind.of(v.kind()).ifPresent(k -> {
                Cells c = Cells.unpack(v.cells());
                var plot = ZoneShape.of(c, k, v.id(), plots);
                plots.add(plot);
                out.add(new Shown(v, k, plot));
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
    private final ZoneBrush brush = new ZoneBrush();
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
        brush.clear();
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
        if (contains(x, y)) return true;
        if (picked == null || button != 0 || !screen.overGround(x, y)) return false;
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
            BlockPos to = screen.overGround(x, y) ? screen.input.groundAt(x, y) : null;
            if (to == null) {
                Component message = ZoneBrush.text("cancelled");
                screen.toast(message);
                TownInk.announce(List.of(message));
            } else if (picked != null && Minecraft.getInstance().getConnection() != null) {
                var mask = brush.preview(screen, dragFrom, to, picked, erasing);
                PacketDistributor.sendToServer(new DistrictNetwork.Paint(picked.id(), dragFrom, to, erasing));
                if (mask != null) {
                    var hint = ZoneBrush.hint(mask);
                    TownInk.announce(List.of(hint));
                    if (mask.clipped()) screen.toast(hint);
                    if (mask.included().cells().contains(to.getX(), to.getZ()))
                        screen.mark(Vec3.atBottomCenterOf(to).add(0, 0.05, 0), erasing ? ERASE : 0xFF000000 | picked.rgb);
                }
            }
            dragFrom = null;
            brush.clear();
            return true;
        }
        if (button == 1 && picked != null && !screen.input.turned()) {
            putDown();
            return true;
        }
        return false;
    }

    boolean contains(double x, double y) {
        return open && (x >= trayX() && x < screen.width - trayX() && y >= trayY() && y < trayY() + CELL + 2 * PAD
                || overTable(x, y));
    }

    private void sendRoad() {
        if (Minecraft.getInstance().getConnection() != null && !road.isEmpty()) {
            PacketDistributor.sendToServer(new DistrictNetwork.Road(List.copyOf(road), width));
        }
        road.clear();
    }

    // --- drawing ---

    void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        if (!open && !TerritoryLayer.shown() && !screen.townPage.zoning()) return;
        int hovered = open ? rowAt(mouseX, mouseY) : NONE;
        if (open && hovered == NONE && picked == null && screen.overGround(mouseX, mouseY))
            hovered = plotAt(screen.input.groundAt(mouseX, mouseY));
        int active = hovered != NONE ? book.get(hovered).view().id() : screen.townPage.zoneFocus(mouseX, mouseY);
        var layer = new ZoneLayer(g, screen.width, screen.height);
        ZoneDraft mask = null;
        if (open && picked != null && dragFrom != null && screen.overGround(mouseX, mouseY)) {
            BlockPos to = screen.input.groundAt(mouseX, mouseY);
            if (to != null) mask = brush.preview(screen, dragFrom, to, picked, erasing);
        }
        var focus = new Focus(active, mask != null && mask.joins() ? mask.overlaps() : List.of());
        // Show both sides of a join in the map and the list before the mouse is released.
        for (var d : book) if (focus.has(d)) layer.mesh.add(d.plot(), true, d.view().priority() == 0, false);
        for (var d : book) if (!focus.has(d)) layer.mesh.add(d.plot(), false, d.view().priority() == 0, focus.on());
        layer.mesh.finish();
        if (mask != null) mask.draw(layer.mesh);
        if (open) for (int i = 1; i < road.size(); i++)
            layer.road(road.get(i - 1), road.get(i), 0xFF000000 | DistrictKind.ROAD.rgb);
        g.flush();
        names(g, font, layer.mesh, focus);
        if (!open) return;
        if (picked != null) {
            boolean drawing = dragFrom != null;
            String key = Screen.hasShiftDown() ? "erase" : picked == DistrictKind.ROAD ? "road" : "hint";
            Component message = !drawing ? ZoneBrush.text(key, Component.translatable(kindKey(picked)), width)
                    : mask == null ? ZoneBrush.text("release") : ZoneBrush.hint(mask);
            TownInk.planningHint(g, font, screen.width, trayY() - 16, message,
                    drawing && (mask == null || mask.clipped()), mask != null && mask.joins());
        }
        tray(g, font, mouseX, mouseY);
        table(g, font, focus);
    }

    private record Focus(int id, List<Cells> joining) {
        boolean has(Shown area) { return id == area.view().id() || joining.contains(area.cells()); }
        boolean on() { return id != NONE || !joining.isEmpty(); }
    }

    /** Names and their keys sit above the map. A covered name can collapse to just the seal and item. */
    private void names(GuiGraphics g, Font font, ZoneMesh mesh, Focus focus) {
        int w = screen.width, h = screen.height;
        var anchors = new ArrayList<Anchor>();
        for (Shown d : book) {
            if (d.cells().isEmpty()) continue;
            var p = mesh.centre(d.middle()[0], d.middle()[1]);
            if (p != null) anchors.add(new Anchor(d, (int) p.x(), (int) p.y(), focus.has(d), d.mark().color()));
        }
        var captions = new MapCaptions(w, h);
        captions.reserve(0, 0, w, TownGrid.TOP);
        int foot = open ? h - trayY() + (picked == null ? 2 : 18) : TableWindow.STRIP;
        captions.reserve(0, h - foot, w, foot);
        screen.townPage.reserve(captions);
        if (open) captions.reserve(4, TOP, TABLE_W, ROW * (rows() + 1) + 2);
        anchors.sort(java.util.Comparator.comparingInt(Anchor::order).thenComparingInt(a -> a.d.view().id()));
        var placed = new ArrayList<Caption>();
        for (var a : anchors) {
            int rank = a.d.view().priority();
            boolean priority = rank == 0 || rank > 0 && screen.townPage.zoning()
                    && (rank != WorkPriority.NORMAL.number || a.focus);
            int extra = priority ? 14 : 0;
            String text = font.plainSubstrByWidth(a.d.view().name(), Math.min(150, w / 3));
            var label = captions.at(a.x, a.y, font.width(text) + 33 + extra, 16);
            if (label.isPresent()) placed.add(new Caption(a, label.get(), text, priority));
            else captions.at(a.x, a.y, 30 + extra, 16).ifPresent(b -> placed.add(new Caption(a, b, "", priority)));
        }
        // Draw connectors first, so they can never strike through another name.
        for (var c : placed) {
            if (c.b.mid() != c.a.y) {
                int x = c.a.x, y = c.a.y;
                g.fill(x - 1, Math.min(y, c.b.mid()), x + 2, Math.max(y, c.b.mid()) + 1, ZoneMark.INK);
                g.fill(x, Math.min(y, c.b.mid()), x + 1, Math.max(y, c.b.mid()) + 1, c.a.color);
                g.fill(x - 1, y - 1, x + 2, y + 2, c.a.color);
            }
        }
        for (var c : placed) {
            var b = c.b;
            int x = b.x(), y = b.y();
            g.fill(x, y, x + b.w(), y + b.h(), c.a.focus ? TownInk.SELECT : 0xE5120D0A);
            ZoneLayer.seal(g, c.a.d.mark(), x + 22, b.mid());
            if (c.priority) TownInk.priority(g, font, x + b.w() - 15, y, 14, b.h(),
                    WorkPriority.fromNumber(c.a.d.view().priority()), true, false);
            if (c.a.focus) g.renderOutline(x, y, b.w(), b.h(), TownInk.GOLD);
            TownInk.icon(g, ZonesTab.iconFor(c.a.d.kind()), x + 9, b.mid());
            g.drawString(font, c.text, x + 29, b.mid() - 4, c.a.focus ? TownInk.GOLD : TownInk.INK, false);
        }
    }

    private record Anchor(Shown d, int x, int y, boolean focus, int color) {
        int order() { return focus ? 0 : d.view().priority() == 0 ? 1 : 2; }
    }
    private record Caption(Anchor a, MapCaptions.Bounds b, String text, boolean priority) {}

    // --- the tray and the table ---

    private int trayX() {
        return (screen.width - (KINDS.length + 1) * CELL) / 2 - PAD;
    }

    private int trayY() {
        return TableWindow.trayTop(screen.height, CELL, PAD);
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

    private int offset;

    private TableWindow window() {
        return TableWindow.aboveTray(book.size(), trayY(), TOP, ROW);
    }

    private int rows() { return book.isEmpty() ? 0 : window().rows(); }
    private int first() { return window().clamp(offset); }

    private boolean overTable(double x, double y) {
        return x >= 4 && x < 4 + TABLE_W && y >= TOP && y < TOP + ROW * (rows() + 1) + 2;
    }

    boolean scroll(double x, double y, double amount) {
        if (!open || !overTable(x, y) || rows() >= book.size() || amount == 0) return false;
        offset = window().clamp(first() - (int) Math.signum(amount));
        return true;
    }

    private int rowAt(double x, double y) {
        return x < 4 || x >= 4 + TABLE_W ? NONE : window().hit(offset, y, TOP + ROW, ROW);
    }

    private void table(GuiGraphics g, Font font, Focus focus) {
        int top = TOP, x = 4;
        int count = rows(), begin = first();
        g.fill(x, top, x + TABLE_W, top + ROW * (count + 1) + 2, TownInk.BG);
        if (count < book.size()) {
            int h = count * ROW, y = top + ROW + begin * h / book.size();
            g.fill(x + TABLE_W - 2, y, x + TABLE_W, y + Math.max(1, count * h / book.size()), TownInk.GOLD);
        }
        String span = count < book.size() ? (begin + 1) + "–" + (begin + count) + "/" + book.size() : Integer.toString(book.size());
        TownInk.label(g, font, Component.translatable("screen.exile_command.districts", span).getString(),
                x + 3, top + 2, TABLE_W - 6, PICKED);
        for (int i = begin; i < begin + count; i++) {
            Shown d = book.get(i);
            int y = top + ROW * (i - begin + 1);
            if (focus.has(d)) g.fill(x + 1, y, x + TABLE_W - 1, y + ROW, 0x40FFFFFF);
            ZoneLayer.seal(g, d.mark(), x + 6, y + 5);
            String size = Integer.toString(d.cells().size());
            int right = x + TABLE_W - 5 - font.width(size);
            TownInk.label(g, font, d.view().name(), x + 13, y + 1, right - x - 17, focus.has(d) ? PICKED : TownInk.INK);
            g.drawString(font, size, right, y + 1, TownInk.DIM, false);
        }
    }

    static String kindKey(DistrictKind k) {
        return "district.exile_command." + k.id();
    }
}

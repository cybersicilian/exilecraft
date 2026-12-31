package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.TownInk.*;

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

/** The K tray. Drag to paint, hold Shift to erase and click waypoints to lay a road.
 * A row and its map boundary share a seal. Hover to inspect, click to locate. */
final class DistrictTray {
    private static final int CELL = PlanningShelf.CELL, PAD = PlanningShelf.PAD, NONE = -1;
    private static final int ROW = 15, TABLE_W = 166, TOP = 40, ERASE = 0xE0FF5555;
    private static final DistrictKind[] KINDS = DistrictKind.values();

    /** The town's districts, as the server last sent them. */
    private static List<Shown> book = List.of();
    private static java.util.UUID town = new java.util.UUID(0, 0);

    static java.util.UUID town() { return town; }

    record Shown(DistrictNetwork.View view, DistrictKind kind, ZoneShape plot, boolean fitsYard) implements ZoneDraft.Area {
        Shown(DistrictNetwork.View view, DistrictKind kind, ZoneShape plot) {
            this(view,kind,plot,false);
        }
        /** Compute once for the whole report, including roads listed after a yard. */
        static List<Shown> surveyed(List<Shown> areas) {
            var roads=ZoneStroke.roads(areas);
            return areas.stream().map(d -> d.kind()!=DistrictKind.STOCKPILE ? d
                    : new Shown(d.view(),d.kind(),d.plot(),ZoneStroke.fits(d.cells(),roads))).toList();
        }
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
        book = Shown.surveyed(out);
    }

    private final TacticalScreen screen;
    private final ZonePick surface = new ZonePick();
    private List<Shown> painted;
    private List<ZoneNames.Tag> tags = List.of();
    private int frameWidth, frameHeight;

    void reserveNames(MapCaptions places) {
        if (painted != book || frameWidth != screen.width || frameHeight != screen.height) return;
        for (var tag : tags) {
            var b=tag.box();
            places.reserve(b.x(),b.y(),b.w(),b.h());
        }
    }

    /** The previous image is still the one under the pointer until the next draw. */
    int under(double x, double y) {
        if (painted != book || frameWidth != screen.width || frameHeight != screen.height) return NONE;
        int hit = surface.at(x, y);
        if (hit >= 0) return hit;
        for (var t : tags) if (t.box().contains((int) x, (int) y)) {
            for (int i = 0; i < book.size(); i++) if (book.get(i).view().id() == t.district()) return i;
        }
        return NONE;
    }
    boolean open;
    @Nullable DistrictKind picked;
    int width = Districts.NARROW;
    @Nullable private BlockPos dragFrom;
    private boolean erasing;
    private final ZoneBrush brush = new ZoneBrush();
    private ZoneStroke stroke;
    ZoneStroke stroke() { return stroke; }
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

    void begin(DistrictKind kind) {
        open = true;
        picked = kind;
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
        int peg = screen.ground.painting() ? NONE : pegAt(x, y);
        if (peg != NONE) {
            if (button != 0 || dragFrom != null) return true;
            if (peg == KINDS.length) width = width == Districts.NARROW ? Districts.WIDE : Districts.NARROW;
            else {
                picked = KINDS[peg] == picked ? null : KINDS[peg];
                road.clear();
                screen.input.armed = null;
                screen.plans.drop();
            }
            return true;
        }
        if (!screen.ground.painting() && overTable(x, y)) {
            if (button != 0 || dragFrom != null) return true;
            if (y < TOP + ROW) {
                if (road.isEmpty()) screen.townPage.openAt(TownPage.Tab.ZONES);
            } else {
                int row = rowAt(x, y);
                if (row != NONE) {
                    if (drawn == book && drawnOffset == first()) fly(book.get(row));
                    else screen.toast(word("pick_again"));
                }
            }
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
        return open && !screen.ground.painting() && (shelf().contains(x, y) || overTable(x, y));
    }

    private void sendRoad() {
        if (Minecraft.getInstance().getConnection() != null && !road.isEmpty()) {
            PacketDistributor.sendToServer(new DistrictNetwork.Road(List.copyOf(road), width));
        }
        road.clear();
    }

    // --- drawing ---

    Runnable render(GuiGraphics g, Font font, int mouseX, int mouseY, MapCaptions lots) {
        stroke = null;
        boolean planning = screen.ground.showing();
        if (screen.townPage.mapping() || !planning && !open && !TerritoryLayer.shown() && !screen.townPage.zoning()
                || planning && (!town.equals(screen.townPage.camp.latest().town()) || !screen.ground.showDistricts())) {
            if (painted != null) { painted = null; tags = List.of(); surface.clear(); }
            return () -> {};
        }
        int hovered = open && !planning ? rowAt(mouseX, mouseY) : NONE;
        if ((open || screen.ground.idle()) && hovered == NONE && picked == null && screen.overGround(mouseX, mouseY))
            hovered = under(mouseX, mouseY);
        int active = hovered != NONE ? book.get(hovered).view().id() : screen.townPage.zoneFocus(mouseX, mouseY);
        if (active == NONE && screen.ground.idle()) active = screen.ground.focus();
        shade(g,active,planning);
        var layer = new ZoneLayer(g, screen.width, screen.height);
        ZoneDraft mask = null;
        if (open && picked != null && dragFrom != null && screen.overGround(mouseX, mouseY)) {
            BlockPos to = screen.input.groundAt(mouseX, mouseY);
            if (to != null) {
                mask = brush.preview(screen, dragFrom, to, picked, erasing);
                if (mask != null && planning) stroke = brush.stroke();
            }
        }
        var focus = new Focus(active, mask != null && mask.joins() ? mask.overlaps() : List.of());
        borders(layer.mesh,focus,mask);
        if (open) for (int i = 1; i < road.size(); i++)
            layer.road(road.get(i - 1), road.get(i), 0xFF000000 | DistrictKind.ROAD.rgb);
        g.flush();
        Runnable label = lots == null ? () -> {} : () -> names(g, font, layer.mesh, focus, lots);
        if (lots == null) names(g, font, layer.mesh, focus, new MapCaptions(screen.width,screen.height));
        painted = book;
        frameWidth = screen.width;
        frameHeight = screen.height;
        if (!open) return label;
        if (picked != null) {
            ZoneStroke.guide(g,font,screen.ground.mapWidth(),trayY()-16,picked,width,
                    dragFrom==null?Screen.hasShiftDown():erasing,dragFrom!=null,mask);
        }
        if (planning) return label;
        table(g, font, focus, mouseX, mouseY);
        tray(g, font, mouseX, mouseY);
        drawn = book;
        drawnOffset = first();
        return label;
    }

    private record Focus(int id, List<Cells> joining) {
        boolean has(Shown area) { return id == area.view().id() || joining.contains(area.cells()); }
        boolean on() { return id != NONE || !joining.isEmpty(); }
    }

    void shade(GuiGraphics g, int active, boolean planning) {
        if (screen.ground.building()) return;
        if ((open || planning || screen.townPage.zoning()) && !book.isEmpty()) {
            g.fill(0, 0, screen.width, screen.height, active != NONE ? 0x490F1115 : planning ? 0x1C0F1115 : 0x360F1115);
        }
    }

    void borders(ZoneMesh mesh, Focus focus, @Nullable ZoneDraft mask) {
        // Show both sides of a join in the map and the list before the mouse is released.
        surface.clear();
        if (screen.ground.building()) {
            for (var d:book) mesh.guide(d.plot(),d.view().priority()==0);
            return;
        }
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < book.size(); i++) {
            var d = book.get(i);
            if (focus.has(d) != (pass == 0)) continue;
            mesh.district(d.plot(), pass == 0, d.view().priority() == 0, pass != 0 && focus.on(),
                    surface, i, d.kind().crosses());
        }
        mesh.finish();
        if (mask != null) mask.draw(mesh);
    }

    /** Names and their keys sit above the map. A covered name can collapse to just the seal and item. */
    private void names(GuiGraphics g, Font font, ZoneMesh mesh, Focus focus, MapCaptions captions) {
        int w = screen.width, h = screen.height;
        if (screen.ground.building()) { tags=List.of(); return; }
        boolean shortTools = screen.ground.showing();
        if (shortTools && screen.ground.desk()) screen.ground.reserve(captions);
        else {
        captions.reserve(0, 0, w, shortTools ? 52 : TownGrid.TOP);
        int foot = shortTools ? h - screen.ground.toolY() + (screen.ground.building() ? 37 : 18)
                : open ? h - trayY() + (picked == null ? 2 : 18) : TableWindow.STRIP;
        captions.reserve(0, h - foot, w, foot);
        }
        screen.townPage.reserve(captions);
        if (open && !shortTools) captions.reserve(4, TOP, TABLE_W, ROW * (rows() + 1) + 2);
        tags = ZoneNames.draw(g, font, mesh, captions, book, focus::has, screen.townPage.zoning(), w, null);
    }

    // --- the tray and the table ---

    private PlanningShelf shelf() { return PlanningShelf.tools(screen.width, trayY(), KINDS.length + 1); }
    private int trayY() {
        return screen.ground.painting() ? screen.ground.toolY() : TableWindow.trayTop(screen.height, CELL, PAD);
    }
    private int pegAt(double x, double y) { return shelf().hit(x, y); }

    private void tray(GuiGraphics g, Font font, int mouseX, int mouseY) {
        var shelf = shelf();
        shelf.panel(g);
        int peg = shelf.hit(mouseX, mouseY);
        for (int i = 0; i < KINDS.length; i++) {
            int x = shelf.left(i), y = shelf.top();
            shelf.slot(g, i, KINDS[i] == picked, peg == i);
            FieldGlyph.of(KINDS[i]).center(g, x + CELL / 2, y + 9);
            g.fill(x + 3, y + CELL - 4, x + CELL - 3, y + CELL - 2, 0xFF000000 | KINDS[i].rgb);
        }
        int px = shelf.left(KINDS.length), py = shelf.top();
        shelf.slot(g, KINDS.length, false, peg == KINDS.length);
        // Two verges identify the road width even when the palette is monochrome.
        g.fill(px + 3, py + 4, px + 4, py + 16, SEAM);
        g.fill(px + 15, py + 4, px + 16, py + 16, SEAM);
        g.drawString(font, Integer.toString(width), px + 7, py + 6, picked == DistrictKind.ROAD ? GOLD : INK, false);
        if (peg == KINDS.length) {
            g.renderComponentTooltip(font, List.of(Component.translatable("screen.exile_command.district_width", width)), mouseX, mouseY);
        } else if (peg != NONE) {
            g.renderComponentTooltip(font, List.of(Component.translatable(kindKey(KINDS[peg])),
                    Component.translatable("screen.exile_command.district_verb." + KINDS[peg].id())), mouseX, mouseY);
        }
    }

    private int offset, drawnOffset;
    private List<Shown> drawn = List.of();

    private TableWindow window() {
        return TableWindow.aboveTray(book.size(), trayY(), TOP, ROW);
    }

    private int rows() { return book.isEmpty() ? 0 : window().rows(); }
    private int first() { return window().clamp(offset); }

    private boolean overTable(double x, double y) {
        return x >= 4 && x < 4 + TABLE_W && y >= TOP && y < TOP + ROW * (rows() + 1) + 2;
    }

    boolean scroll(double x, double y, double amount) {
        if (!open || screen.ground.painting() || !overTable(x, y) || amount == 0) return false;
        if (rows() >= book.size()) return true;
        offset = window().clamp(first() - (int) Math.signum(amount));
        return true;
    }

    private int rowAt(double x, double y) {
        return x < 4 || x >= 4 + TABLE_W ? NONE : window().hit(offset, y, TOP + ROW, ROW);
    }

    private void table(GuiGraphics g, Font font, Focus focus, int mx, int my) {
        int top = TOP, x = 4;
        int count = rows(), begin = first();
        int hTable = ROW * (count + 1) + 2;
        boolean link = road.isEmpty() && dragFrom == null;
        boolean hot = link && overTable(mx, my) && my < top + ROW;
        g.fill(x, top, x + TABLE_W, top + hTable, BG);
        g.fill(x, top, x + TABLE_W, top + ROW, hot ? SELECT : HEAD);
        g.renderOutline(x, top, TABLE_W, hTable, SEAM);
        if (count < book.size()) {
            int h = count * ROW, y = top + ROW + begin * h / book.size();
            g.fill(x + TABLE_W - 2, y, x + TABLE_W, y + Math.max(1, count * h / book.size()), TownInk.GOLD);
        }
        String span = count < book.size() ? (begin + 1) + "–" + (begin + count) + "/" + book.size() : Integer.toString(book.size());
        TownInk.label(g, font, Component.translatable("screen.exile_command.districts", span).getString(),
                x + 5, top + 4, TABLE_W - 24, GOLD);
        if (link) g.drawString(font, "›", x + TABLE_W - 12, top + 3, hot ? INK : GOLD, false);
        for (int i = begin; i < begin + count; i++) {
            Shown d = book.get(i);
            int y = top + ROW * (i - begin + 1);
            TownInk.row(g, x + 1, y, TABLE_W - 3, ROW, i, false, focus.has(d));
            FieldGlyph.of(d.kind()).center(g, x + 10, y + 7);
            ZoneLayer.seal(g, d.mark(), x + 23, y + 7);
            String size = Integer.toString(d.cells().size());
            int right = x + TABLE_W - 5 - font.width(size);
            TownInk.label(g, font, d.view().name(), x + 31, y + 4, right - x - 35, focus.has(d) ? GOLD : INK);
            g.drawString(font, size, right, y + 4, focus.has(d) ? INK : DIM, false);
        }
    }

    static String kindKey(DistrictKind k) {
        return "district.exile_command." + k.id();
    }
}

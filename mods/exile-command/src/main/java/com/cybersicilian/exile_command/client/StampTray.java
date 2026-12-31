package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.command.StreetPlan;
import com.cybersicilian.exile_command.net.BuildNetwork;
import com.cybersicilian.exile_command.net.StampNetwork;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The template tray (docs/plans/command-post-rts.md phase 7, #1925; N): the buildings the town may stamp, each its icon
 * on parchment, reddened with a count when the stores lack items for it. Pick one and its footprint follows the cursor
 * on the ground, its door side in gold; R turns it a quarter, a click stamps it for the town's builders to raise from
 * the stores (a drag lays a row and the template stays picked), and right-click or Esc puts it down.
 * Words wait on hover.
 *
 * <p>The tray's last cell is the outline (docs/commissions.md): click two corners on the ground and the town decides
 * what to build there, from who needs a workplace and what the stores hold. The outline is never smaller than the
 * least a building takes ({@link #LEAST} a side); R moves its door side.
 */
public final class StampTray {
    private static final int CELL = PlanningShelf.CELL, PAD = PlanningShelf.PAD, NONE = -1;
    private static final int PICKED = TownInk.GOLD, DIM = TownInk.DIM, GHOST = 0xE07FD4FF, DOOR = TownInk.GOLD, BAD = 0xFFFF6050;

    private static StampNetwork.Book book = StampNetwork.Book.NONE;
    private static com.cybersicilian.exile_command.net.PlanCosts costs;
    private static List<StampNetwork.Pin> footprints=List.of();
    static void orders(BuildNetwork.Works orders) {
        footprints=VisibleSites.reconcile(book.townId(),footprints,orders);
    }

    private int quotedLots = 1;
    private LotFrame.Warning warning=LotFrame.Warning.NONE;
    LotFrame.Warning warning() { return warning; }

    public static void costs(com.cybersicilian.exile_command.net.PlanCosts data) {
        if (TacticalView.active && book.town() && book.townId().equals(data.town())) costs = data;
    }
    int lots() { return quotedLots; }
    com.cybersicilian.exile_command.net.PlanCosts.Quote quote() {
        var material = estimate();
        if (costs==null || material==null || !costs.town().equals(book.townId())) return null;
        for (var quote:costs.choices()) {
            if (quote.plan().equals(picked) && quote.variant().equals(material.wood())
                    && material.gaps().get(quotedLots-1)==quote.shortage(quotedLots)) return quote;
        }
        return null;
    }

    private final TacticalScreen screen;
    /** The tray is out (N). */
    boolean open;
    /** The template picked, by blueprint id; null while none is. */
    @Nullable private String picked;
    private String timber = "";

    private void pick(String id) {
        quotedLots=1;
        warning=LotFrame.Warning.NONE;
        picked = id;
        timber = "";
    }

    private MaterialBar bar(StampNetwork.Row row) {
        String preferred = start == null ? timber : drag.wood();
        return screen.ground.desk() && screen.ground.building()
                ? MaterialBar.planning(row,preferred,screen.ground.mapWidth(),trayY())
                : new MaterialBar(row, preferred, screen.ground.mapWidth() / 2, trayY() - 35);
    }

    private boolean rotateTimber(int by) {
        var row = pickedRow();
        if (row == null || row.options().size() < 2 || start != null) return false;
        var material = row.material(timber);
        var species = row.species();
        int at = species.indexOf(material.species());
        timber = bar(row).species(species.get(Math.floorMod(at + by, species.size())));
        TownInk.announce(bar(row).tip(timber));
        return true;
    }

    private boolean overTimber(double x, double y) {
        var row = pickedRow();
        return open && row != null && !row.options().isEmpty() && bar(row).contains(x, y, bill);
    }

    @Nullable private StampIntent drag;
    @Nullable private StampNetwork.Book drawn;
    private int drawnFirst, drawnWidth, drawnHeight;
    private boolean bill;

    private boolean fresh() {
        return drawn == book && drawnFirst == first && drawnWidth == screen.width && drawnHeight == screen.height;
    }

    /** Quarter turns clockwise from the template's own facing (door north). */
    private int turns, first;
    private int age;
    private String requestedRoom = "";

    void survey() { send("", BlockPos.ZERO); }

    List<StampNetwork.Pin> pins(java.util.UUID town) {
        return book.town() && town.equals(book.townId()) ? footprints : List.of();
    }

    boolean waiting() { return !requestedRoom.isEmpty(); }

    void begin(String id, java.util.UUID town) {
        open = true;
        age = 0;
        drawn = null;
        if (book.townId().equals(town) && book.rows().stream().anyMatch(r -> r.id().equals(id))) {
            pick(id);
        } else {
            requestedRoom = id;
            previous = book;
            survey();
        }
    }

    void forPlan(String path) {
        forRoom("exile_command:stamp/" + path);
    }
    private boolean fromTown;
    @Nullable private StampNetwork.Book previous;

    /** Wait for this town's current plans before choosing. No order goes out until a new ground click. */
    void forRoom(String room) {
        screen.tool(GLFW.GLFW_KEY_N);
        requestedRoom = room;
        previous = book;
        fromTown = true;
    }

    void tick() {
        if (!open) return;
        if (++age % 160 == 0) send("", BlockPos.ZERO);
        if (requestedRoom.isEmpty() || previous == book) return;
        if (screen.ground.building() && !screen.townPage.camp.latest().town().equals(book.townId())) {
            screen.closeTools();
            screen.toast(text("unchanged"));
            return;
        }
        int at = book.forRoom(requestedRoom);
        if (requestedRoom.contains(":")) {
            for (int i = 0; i < book.rows().size(); i++) if (requestedRoom.equals(book.rows().get(i).id())) at = i;
        }
        if (at < 0) {
            screen.toast(text("no_room", SupplyTable.label(requestedRoom)));
            if (screen.ground.building()) screen.closeTools();
            else screen.townPage.afterPlan(false);
            return;
        }
        requestedRoom = "";
        previous = null;
        pick(book.rows().get(at).id());
        first = at / capacity() * capacity();
        screen.toast(text("room_plan", name(picked)));
    }

    private boolean canInspect() {
        return (open || screen.ground.idle() && screen.townPage.camp.latest().town().equals(book.townId()))
                && picked == null && !outlining && !capturing && !waiting();
    }

    boolean inspecting(double x, double y) {
        return canInspect() && PlannedLots.hit(footprints, screen, x, y) != null;
    }
    private static final int PREVIOUS = -2, NEXT = -3;
    @Nullable private BlockPos start;
    @Nullable private static Component receipt;
    /** Capturing (C, #3188): the box's first corner once clicked, null before; {@link #capturing} while the mode is on. */
    @Nullable private BlockPos corner;
    private boolean capturing;
    /** Outlining: {@link #corner} is its first corner once clicked. */
    private boolean outlining;
    /** The least and most an outline's side may be (the server's {@code Commissions.LEAST} and {@code MOST}). */
    private static final int LEAST = 9, MOST = 24;

    StampTray(TacticalScreen screen) {
        this.screen = screen;
    }

    /** The server's book, kept while a view is open. */
    public static void received(StampNetwork.Book msg) {
        if (!TacticalView.active) return;
        book = msg;
        footprints = msg.pins();
        costs = null;
        if (!msg.feedback().isEmpty()) receipt = text(msg.feedback(), msg.sites());
    }

    /** The view closed: forget the town's templates. */
    static void end() {
        book = StampNetwork.Book.NONE;
        footprints = List.of();
        costs = null;
        receipt = null;
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("city.exile_command." + key, args);
    }

    void openTray() {
        open = true;
        drawn = null;
        age = 0;
        send("", BlockPos.ZERO);
    }

    void drop() {
        warning=LotFrame.Warning.NONE;
        requestedRoom = "";
        previous = null;
        fromTown = false;
        start = null;
        drag = null;
        picked = null;
        capturing = false;
        outlining = false;
        corner = null;
    }

    /** The outline's far corner for a cursor at {@code at}: at least {@link #LEAST} a side, away from the first corner. */
    private BlockPos far(BlockPos at) {
        int dx = at.getX() - corner.getX(), dz = at.getZ() - corner.getZ();
        int sx = dx < 0 ? -1 : 1, sz = dz < 0 ? -1 : 1;
        return new BlockPos(corner.getX() + sx * Math.max(LEAST - 1, Math.abs(dx)), at.getY(), corner.getZ() + sz * Math.max(LEAST - 1, Math.abs(dz)));
    }

    private boolean tooBig(BlockPos far) {
        return Math.abs(far.getX() - corner.getX()) >= MOST || Math.abs(far.getZ() - corner.getZ()) >= MOST;
    }

    private void putDown() {
        boolean back = fromTown;
        drop();
        if (back) {
            open = false;
            screen.townPage.afterPlan(true);
        }
    }

    boolean key(int key) {
        if (fromTown && key == GLFW.GLFW_KEY_ESCAPE) {
            putDown();
            return true;
        }
        if (key == GLFW.GLFW_KEY_N) {
            screen.tool(key);
            return true;
        }
        if (open && start == null && (key == GLFW.GLFW_KEY_M || key == GLFW.GLFW_KEY_HOME)) {
            var row = pickedRow();
            if (row != null && !row.options().isEmpty()) {
                var t = row.material(timber);
                timber = key == GLFW.GLFW_KEY_HOME ? "" : bar(row).style(!t.masonry());
                TownInk.announce(bar(row).tip(timber));
                return true;
            }
        }
        if (open && key == GLFW.GLFW_KEY_LEFT_BRACKET) return rotateTimber(-1);
        if (open && key == GLFW.GLFW_KEY_RIGHT_BRACKET) return rotateTimber(1);
        if (key == GLFW.GLFW_KEY_C && open) {
            screen.ground.clear();
            boolean enable = !capturing;
            drop();
            capturing = enable;
            return true;
        }
        if (open && !screen.ground.building() && (key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_PAGE_DOWN)) {
            page(key == GLFW.GLFW_KEY_PAGE_UP ? -1 : 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && (picked != null || capturing || outlining)) {
            drop();
            return true;
        }
        if (key == GLFW.GLFW_KEY_R && (picked != null || outlining)) {
            turns = (turns + 1) % 4;
            return true;
        }
        return false;
    }

    private void send(String id, BlockPos at) {
        if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(new StampNetwork.Order(id, at, turns));
    }

    /** A press on the tray picks a template; with one picked, a left click on the ground stamps it. */
    boolean click(double x, double y, int button) {
        // A reordered book or page can put a different stamp under the same pointer.
        if (open && button == 0 && !fresh()) {
            screen.toast(TownInk.word("pick_again"));
            return true;
        }
        if (overTimber(x, y)) {
            var row = pickedRow();
            if (button == 0 && start == null && row != null) {
                var palette = bar(row);
                int index = palette.hit(x, y);
                if (index < 0) return true;
                timber = palette.value(index);
                TownInk.announce(palette.tip(timber));
            }
            return true;
        }
        int cell = open && !screen.ground.building() ? cellAt(x, y) : NONE;
        if (button == 0 && !requestedRoom.isEmpty()) {
            if (cell == NONE) return true;
            drop();
        }
        if (cell == PREVIOUS || cell == NEXT) {
            if (button == 0) page(cell == NEXT ? 1 : -1);
            return true;
        }
        if (cell != NONE) {
            if (button == 0 && cell == book.rows().size()) {
                boolean on = !outlining;
                drop();
                outlining = on;
                screen.input.armed = null;
                screen.plans.drop();
                screen.districts.drop();
            } else if (button == 0 && cell < book.rows().size()) {
                capturing = outlining = false;
                corner = start = null;
                String id = book.rows().get(cell).id();
                pick(id.equals(picked) ? null : id);
                screen.input.armed = null;
                screen.plans.drop();
                screen.districts.drop();
            }
            return true;
        }
        if (open && !screen.ground.building() && shelf().contains(x, y)) return true;
        if (button == 0 && canInspect()) {
            var pin = PlannedLots.hit(footprints, screen, x, y);
            if (pin != null) {
                screen.townPage.showWorks();
                WorksTab.inspect(book.townId(), pin.site());
                return true;
            }
        }
        if (button == 0 && (picked != null || capturing || outlining) && !screen.overGround(x, y)) return true;
        if (capturing && button == 0) {
            BlockPos at = screen.input.groundAt(x, y);
            if (at == null) return true;
            screen.mark(Vec3.atBottomCenterOf(at).add(0, 0.05, 0), GHOST);
            if (corner == null) {
                corner = at;
            } else {
                if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(new StampNetwork.Capture(corner, at));
                drop();
            }
            return true;
        }
        if (outlining && button == 0) {
            BlockPos at = screen.input.groundAt(x, y);
            if (at == null) return true;
            if (corner == null) {
                corner = at;
                screen.mark(Vec3.atBottomCenterOf(at).add(0, 0.05, 0), GHOST);
            } else if (!tooBig(far(at))) {
                if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(new BuildNetwork.Outline(corner, far(at), turns));
                corner = null;                                 // the mode stays: the next outline is two clicks more
            }
            return true;
        }
        if (picked == null || button != 0) return false;
        var brush = pickedRow();
        if (brush == null) return true;
        start = screen.input.groundAt(x, y);
        if (start != null) drag = StampIntent.begin(book, brush, timber);
        return true;
    }

    /** A right click (not a camera turn) puts the template down; false when it isn't the tray's. */
    boolean released(double x, double y, int button) {
        if (button == 0 && start != null) {
            BlockPos a = start;
            var placed = drag;
            BlockPos b = screen.overGround(x, y) ? screen.input.groundAt(x, y) : null;
            start = null;
            drag = null;
            var row = pickedRow();
            if (placed == null || !placed.matches(book, row) || b == null) {
                var message = text("unchanged");
                TownInk.announce(List.of(message));
                screen.toast(message);
                return true;
            }
            var street = line(row, a, b);
            if (street.tooLong()) screen.toast(text("too_long", StreetPlan.LIMIT));
            else if (Minecraft.getInstance().getConnection() != null) {
                PacketDistributor.sendToServer(new StampNetwork.Order(row.id(), a, b, turns, Screen.hasShiftDown(), placed.wood()));
                quotedLots=1;
                warning=LotFrame.Warning.NONE;
            }
            return true;
        }
        if (button == 1 && (fromTown || picked != null || capturing || outlining) && !screen.input.turned()) {
            putDown();
            return true;
        }
        return false;
    }

    private StreetPlan line(StampNetwork.Row row, BlockPos a, BlockPos b) {
        return StreetPlan.draw(row.width(), row.depth(), turns, new StreetPlan.Lot(a.getX(), a.getZ()),
                new StreetPlan.Lot(b.getX(), b.getZ()));
    }

    boolean contains(double x, double y) {
        if (overTimber(x, y)) return true;
        return open && !screen.ground.building() && shelf().contains(x, y);
    }

    @Nullable
    StampNetwork.Timber estimate() {
        var row = pickedRow();
        return row == null || row.options().isEmpty() ? null : row.material(start == null ? timber : drag.wood());
    }

    StampNetwork.Pin over(double x, double y) {
        return canInspect() && !screen.ground.contains(x, y) ? PlannedLots.hit(footprints, screen, x, y) : null;
    }

    void reserveLots(MapCaptions places) {
        if (canInspect()) PlannedLots.reserve(footprints,screen,places);
    }

    private StampNetwork.Row pickedRow() {
        for (StampNetwork.Row r : book.rows()) if (r.id().equals(picked)) return r;
        return null;
    }

    // --- drawing ---

    void render(GuiGraphics g, Font font, int mouseX, int mouseY, MapCaptions labels) {
        // Preserve the last footprint while the pointer crosses the rail. A blocked review must not
        // turn into a valid action just because the ground is no longer under the pointer.
        if (picked==null || !screen.ground.building()) {
            quotedLots=1;
            warning=LotFrame.Warning.NONE;
        }
        if (receipt != null) {
            screen.toast(receipt);
            receipt = null;
        }
        if (open || canInspect()) PlannedLots.render(footprints, screen, g, font, mouseX, mouseY,
                canInspect() && !screen.ground.contains(mouseX, mouseY) && !contains(mouseX, mouseY) && !screen.layers.contains(mouseX, mouseY), labels);
        StampNetwork.Row row = pickedRow();
        if (row == null && picked != null) {
            if (screen.ground.building()) {
                screen.closeTools();
                screen.toast(text("unchanged"));
            } else picked = null;
        }
        bill = !(screen.ground.desk() && screen.ground.building()) && row != null && !row.options().isEmpty() && start == null && !Screen.hasShiftDown();
        if (row != null && (start == null || drag.matches(book, row)) && screen.overGround(mouseX, mouseY))
            ghost(g, font, row, mouseX, mouseY, labels);
        if (outlining) {
            if (corner != null && !contains(mouseX, mouseY)) outline(g, font, mouseX, mouseY);
            g.drawCenteredString(font, Component.translatable(corner == null ? "screen.exile_command.outline_first" : "screen.exile_command.outline_second"),
                    screen.width / 2, screen.height / 2 + 12, PICKED);
        }
        // An outline's answer: say how it went, and show the bill once the building is on the ground.
        if (WorksTab.raised()) screen.townPage.showWorks();
        Component news = WorksTab.takeNews();
        if (news != null) screen.toast(news);
        if (open && row != null && !row.options().isEmpty())
            bar(row).render(g, font, mouseX, mouseY, bill, start != null);
        if (open) {
            if (!screen.ground.building()) tray(g, font, mouseX, mouseY);
            drawn = book;
            drawnFirst = first;
            drawnWidth = screen.width;
            drawnHeight = screen.height;
        }
    }

    /** The outline from the first corner to the cursor, its door side in gold, red when it is too big, with its size. */
    private void outline(GuiGraphics g, Font font, int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getInstance();
        BlockPos at = screen.input.groundAt(mouseX, mouseY);
        if (mc.level == null || at == null) return;
        BlockPos far = far(at);
        int x0 = Math.min(corner.getX(), far.getX()), z0 = Math.min(corner.getZ(), far.getZ());
        int fx = Math.abs(far.getX() - corner.getX()) + 1, fz = Math.abs(far.getZ() - corner.getZ()) + 1;
        double y = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, corner.getX(), corner.getZ()) + 0.05;
        Vec3[] c = {new Vec3(x0, y, z0), new Vec3(x0 + fx, y, z0), new Vec3(x0 + fx, y, z0 + fz), new Vec3(x0, y, z0 + fz)};
        int line = tooBig(far) ? BAD : GHOST;
        for (int i = 0; i < 4; i++) {
            Draw.path(g, screen.width, screen.height, c[i], c[(i + 1) % 4], i == turns && line == GHOST ? DOOR : line);
            Draw.path(g, screen.width, screen.height, c[i], c[i].add(0, 2, 0), line);
        }
        g.drawString(font, fx + " x " + fz, mouseX + 10, mouseY - 4, line == BAD ? BAD : PICKED);
    }

    /** The footprint the click would stamp, standing on the ground, its door side in gold. */
    private void ghost(GuiGraphics g, Font font, StampNetwork.Row row, int mouseX, int mouseY, MapCaptions labels) {
        Minecraft mc = Minecraft.getInstance();
        BlockPos end = screen.input.groundAt(mouseX, mouseY);
        if (mc.level == null || end == null) {
            warning=LotFrame.Warning.UNSEEN;
            return;
        }
        var street = line(row, start == null ? end : start, end);
        int hidden = 0;
        var frame = ZoneLayer.lots(g, screen.width, screen.height);
        for (var lot : street.lots()) {
            boolean loaded = mc.level.hasChunk(lot.x() >> 4, lot.z() >> 4);
            int y = loaded ? mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, lot.x(), lot.z()) : end.getY();
            BlockPos at = new BlockPos(lot.x(), y, lot.z());
            boolean seen = loaded && screen.seesGround(at);
            if (!seen) hidden++;
            frame.paint(at.getX()-street.width()/2, at.getY()+.05, at.getZ()-street.depth()/2,
                    street.width(), street.depth(), turns, GHOST, !seen || street.tooLong(), true, labels);
        }
        g.flush();
        int count = street.lots().size();
        quotedLots = count;
        warning=LotFrame.Warning.of(street.tooLong(),hidden);
        int missing = row.material(start == null ? timber : drag.wood()).gaps().get(count - 1);
        Component line = street.tooLong() ? text("too_long", StreetPlan.LIMIT)
                : start == null ? text("brush", name(row.id()))
                : text(missing > 0 ? "need" : "ready", name(row.id()), count, missing);
        if (Screen.hasShiftDown() && !street.tooLong()) line = text("draft_row", name(row.id()), count, missing);
        if (hidden > 0 && !street.tooLong()) line = text("hidden_lots", hidden, count);
        if (screen.ground.desk() && screen.ground.building()) {
            // The right side owns the exact bill and warnings. Only a draft changes what release will do.
            if (Screen.hasShiftDown() && warning == LotFrame.Warning.NONE)
                TownInk.planningHint(g,font,screen.ground.mapWidth(),trayY()-37,TownDesk.t("draft_help",count),false);
            return;
        }
        if (bill && bar(row).layout().folded()) {
            if (hidden == 0 && !street.tooLong()) return;
            bill = false;
        }
        TownInk.planningHint(g, font, screen.ground.mapWidth(), trayY() - 16, line, hidden > 0 || street.tooLong());
    }

    private PlanningShelf shelf() { return PlanningShelf.tools(screen.width, trayY(), shown()); }

    /** One row above the plan table's tray, so neither hides the other. */
    private int trayY() {
        return screen.ground.building() ? screen.ground.toolY() : TableWindow.trayTop(screen.height, CELL, PAD);
    }

    private int capacity() {
        return Math.max(1, (screen.width - 2 * PAD - 12) / CELL - 3);
    }

    private int slots() { return Math.min(capacity(), book.rows().size()); }
    private boolean paged() { return book.rows().size() > capacity(); }
    private int shown() {
        first = Math.clamp(first, 0, Math.max(0, book.rows().size() - slots()));
        return slots() + (paged() ? 3 : 1);
    }
    private void page(int dir) {
        first = Math.clamp(first + dir * capacity(), 0, Math.max(0, book.rows().size() - slots()));
    }
    boolean scroll(double x, double y, double dy) {
        if (!open || !contains(x, y) || dy == 0) return false;
        if (overTimber(x, y) || !paged()) return true;
        page(dy > 0 ? -1 : 1);
        return true;
    }

    private int cellAt(double x, double y) {
        var shelf = shelf();
        int cells = shelf.slots(), i = shelf.hit(x, y);
        if (i < 0) return NONE;
        if (i == cells - 1) return book.rows().size();
        if (paged() && (i == 0 || i == cells - 2)) return i == 0 ? PREVIOUS : NEXT;
        return first + i - (paged() ? 1 : 0);
    }

    private void tray(GuiGraphics g, Font font, int mouseX, int mouseY) {
        List<StampNetwork.Row> rows = book.rows();
        var shelf = shelf();
        int hovered = cellAt(mouseX, mouseY);
        int cells = shelf.slots(), y0 = shelf.y();
        shelf.panel(g);
        if (paged()) {
            for (int i : new int[]{0, cells - 2}) {
                boolean next = i > 0, enabled = next ? first + slots() < rows.size() : first > 0;
                shelf.slot(g, i, false, enabled && hovered == (next ? NEXT : PREVIOUS));
                g.drawCenteredString(font, next ? "›" : "‹", shelf.left(i) + 10, shelf.top() + 6, enabled ? PICKED : DIM);
            }
        }
        for (int i = 0; i < slots(); i++) {
            StampNetwork.Row r = rows.get(first + i);
            int index = i + (paged() ? 1 : 0), cx = shelf.left(index), cy = shelf.top();
            boolean current = r.id().equals(picked);
            shelf.slot(g, index, current, hovered == first + i);
            g.renderItem(icon(r), cx + 2, cy + 2);
            if (r.material(current && start != null ? drag.wood() : timber).gaps().getFirst() > 0)
                PlanningShelf.shortage(g, cx + 18, cy + 18);
        }
        shelf.slot(g, cells - 1, outlining, hovered == rows.size());
        g.renderItem(new ItemStack(Items.MAP), shelf.left(cells - 1) + 2, shelf.top() + 2);
        if (capturing) {
            String key = corner == null ? "screen.exile_command.capture_first" : "screen.exile_command.capture_second";
            g.drawCenteredString(font, Component.translatable(key), screen.width / 2, y0 - 10, DIM);
        } else if (!book.town()) {
            String key = "screen.exile_command.stamp_no_town";
            g.drawCenteredString(font, Component.translatable(key), screen.width / 2, y0 - 10, DIM);
        }
        if (hovered == rows.size()) {
            g.renderComponentTooltip(font, List.of(Component.translatable("screen.exile_command.outline"),
                    Component.translatable("screen.exile_command.outline_tip", LEAST, LEAST)), mouseX, mouseY);
        }
        if (hovered == PREVIOUS || hovered == NEXT)
            g.renderTooltip(font, text("more", first + 1, first + slots(), rows.size()), mouseX, mouseY);
        if (hovered >= 0 && hovered < rows.size()) {
            StampNetwork.Row r = rows.get(hovered);
            List<Component> tip = new ArrayList<>();
            tip.add(name(r.id()));
            ResourceLocation id = ResourceLocation.tryParse(r.id());
            if (id != null) {
                String key = "blueprint." + id.getNamespace() + "." + id.getPath().replace('/', '.') + ".purpose";
                if (net.minecraft.client.resources.language.I18n.exists(key)) tip.add(Component.translatable(key));
            }
            tip.add(text("stamp_help"));
            tip.add(Component.translatable("screen.exile_command.stamp_size", r.width(), r.depth()));
            tip.add(r.material(timber).gaps().getFirst() > 0 ? Component.translatable("screen.exile_command.stamp_lacking", r.material(timber).gaps().getFirst())
                    : Component.translatable("screen.exile_command.stamp_paid"));
            g.renderComponentTooltip(font, tip, mouseX, mouseY);
        }
    }

    private static ItemStack icon(StampNetwork.Row r) {
        ResourceLocation id = r.icon().isEmpty() ? null : ResourceLocation.tryParse(r.icon());
        if (id != null && BuiltInRegistries.ITEM.containsKey(id)) return new ItemStack(BuiltInRegistries.ITEM.get(id));
        return new ItemStack(Items.PAPER);
    }

    /** A template's name: {@code blueprint.<ns>.<path with dots>}. */
    static Component name(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? Component.literal(id) : Component.translatableWithFallback("blueprint." + rl.getNamespace()
                + "." + rl.getPath().replace('/', '.'), rl.getPath().substring(rl.getPath().lastIndexOf('/') + 1).replace('_', ' '));
    }
}

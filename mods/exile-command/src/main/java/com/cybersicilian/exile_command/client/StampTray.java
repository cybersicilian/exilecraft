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
    private static final int CELL = 20, PAD = 3, NONE = -1;
    private static final int WOOD = 0xE0402A18, PARCHMENT = 0xF0E8D8B0, SHORT = 0xF0D8A090, PICKED = 0xFFFFD27F,
            GHOST = 0xE07FD4FF, DOOR = 0xFFFFD27F, DIM = 0xFFFFB070, BAD = 0xFFFF6050;

    private static StampNetwork.Book book = StampNetwork.Book.NONE;

    private final TacticalScreen screen;
    /** The tray is out (N). */
    boolean open;
    /** The template picked, by blueprint id; null while none is. */
    @Nullable private String picked;
    private String timber = "";

    private void pick(String id) {
        picked = id;
        timber = "";
    }

    private MaterialBar bar(StampNetwork.Row row) {
        return new MaterialBar(row, timber, screen.width / 2, trayY() - 35);
    }

    private boolean rotateTimber(int by) {
        var row = pickedRow();
        if (row == null || row.options().size() < 2 || start != null) return false;
        var material = row.material(timber);
        var species = row.species();
        int at = species.indexOf(material.species());
        timber = row.choose(species.get(Math.floorMod(at + by, species.size())), material.masonry());
        TownInk.announce(bar(row).tip(timber));
        return true;
    }

    private boolean overTimber(double x, double y) {
        var row = pickedRow();
        return open && row != null && !row.options().isEmpty() && bar(row).hit(x, y) >= 0;
    }

    private String dragging = "";

    /** Quarter turns clockwise from the template's own facing (door north). */
    private int turns, first;
    private int age;
    private String requestedRoom = "";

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
        int at = book.forRoom(requestedRoom);
        if (requestedRoom.contains(":")) {
            for (int i = 0; i < book.rows().size(); i++) if (requestedRoom.equals(book.rows().get(i).id())) at = i;
        }
        if (at < 0) {
            screen.toast(text("no_room", SupplyTable.label(requestedRoom)));
            screen.townPage.afterPlan(false);
            return;
        }
        requestedRoom = "";
        previous = null;
        pick(book.rows().get(at).id());
        first = at / capacity() * capacity();
        screen.toast(text("room_plan", name(picked)));
    }

    private boolean canInspect() { return open && picked == null && !outlining && !capturing; }

    boolean inspecting(double x, double y) {
        return canInspect() && PlannedLots.hit(book, screen, x, y) != null;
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
        if (!msg.feedback().isEmpty()) receipt = text(msg.feedback(), msg.sites());
    }

    /** The view closed: forget the town's templates. */
    static void end() {
        book = StampNetwork.Book.NONE;
        receipt = null;
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("city.exile_command." + key, args);
    }

    void openTray() {
        open = true;
        age = 0;
        send("", BlockPos.ZERO);
    }

    void drop() {
        requestedRoom = "";
        previous = null;
        fromTown = false;
        start = null;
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
                timber = key == GLFW.GLFW_KEY_HOME ? "" : row.choose(t.species(), !t.masonry());
                TownInk.announce(bar(row).tip(timber));
                return true;
            }
        }
        if (open && key == GLFW.GLFW_KEY_LEFT_BRACKET) return rotateTimber(-1);
        if (open && key == GLFW.GLFW_KEY_RIGHT_BRACKET) return rotateTimber(1);
        if (key == GLFW.GLFW_KEY_C && open) {
            boolean enable = !capturing;
            drop();
            capturing = enable;
            return true;
        }
        if (open && (key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_PAGE_DOWN)) {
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
        if (overTimber(x, y)) {
            var row = pickedRow();
            if (button == 0 && start == null && row != null) {
                var palette = bar(row);
                timber = palette.value(palette.hit(x, y));
                TownInk.announce(palette.tip(timber));
            }
            return true;
        }
        int cell = open ? cellAt(x, y) : NONE;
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
        if (button == 0 && canInspect()) {
            var pin = PlannedLots.hit(book, screen, x, y);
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
        start = screen.input.groundAt(x, y);
        var brush = pickedRow();
        dragging = brush == null ? "" : brush.material(timber).wood();
        return true;
    }

    /** A right click (not a camera turn) puts the template down; false when it isn't the tray's. */
    boolean released(double x, double y, int button) {
        if (button == 0 && start != null) {
            BlockPos a = start;
            start = null;
            BlockPos b = screen.overGround(x, y) ? screen.input.groundAt(x, y) : null;
            var row = pickedRow();
            if (row == null || b == null) {
                var message = text("unchanged");
                TownInk.announce(List.of(message));
                screen.toast(message);
                return true;
            }
            var street = line(row, a, b);
            if (street.tooLong()) screen.toast(text("too_long", StreetPlan.LIMIT));
            else if (Minecraft.getInstance().getConnection() != null) {
                PacketDistributor.sendToServer(new StampNetwork.Order(row.id(), a, b, turns, Screen.hasShiftDown(), dragging));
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
        return open && cellAt(x, y) != NONE;
    }

    @Nullable
    private StampNetwork.Row pickedRow() {
        for (StampNetwork.Row r : book.rows()) if (r.id().equals(picked)) return r;
        return null;
    }

    // --- drawing ---

    void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        if (receipt != null) {
            screen.toast(receipt);
            receipt = null;
        }
        if (open) PlannedLots.render(book, screen, g, font, mouseX, mouseY,
                canInspect() && !contains(mouseX, mouseY) && !screen.layers.contains(mouseX, mouseY));
        StampNetwork.Row row = pickedRow();
        if (row == null && picked != null) picked = null; // the template left the book
        if (row != null) {
            if (screen.overGround(mouseX, mouseY)) ghost(g, font, row, mouseX, mouseY);
        }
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
            new MaterialBar(row, start == null ? timber : dragging, screen.width / 2, trayY() - 35)
                    .render(g, font, mouseX, mouseY);
        if (open) tray(g, font, mouseX, mouseY);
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
    private void ghost(GuiGraphics g, Font font, StampNetwork.Row row, int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getInstance();
        BlockPos end = screen.input.groundAt(mouseX, mouseY);
        if (mc.level == null || end == null) return;
        var street = line(row, start == null ? end : start, end);
        int hidden = 0;
        for (var lot : street.lots()) {
            boolean loaded = mc.level.hasChunk(lot.x() >> 4, lot.z() >> 4);
            int y = loaded ? mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, lot.x(), lot.z()) : end.getY();
            BlockPos at = new BlockPos(lot.x(), y, lot.z());
            boolean seen = loaded && screen.seesGround(at);
            if (!seen) hidden++;
            footprint(g, at, street.width(), street.depth(), seen && !street.tooLong() ? GHOST : BAD);
        }
        int count = street.lots().size();
        int missing = row.material(start == null ? timber : dragging).gaps().get(count - 1);
        Component line = street.tooLong() ? text("too_long", StreetPlan.LIMIT)
                : start == null ? text("brush", name(row.id()))
                : text(missing > 0 ? "need" : "ready", name(row.id()), count, missing);
        if (Screen.hasShiftDown() && !street.tooLong()) line = text("draft_row", name(row.id()), count, missing);
        if (hidden > 0 && !street.tooLong()) line = text("hidden_lots", hidden, count);
        TownInk.planningHint(g, font, screen.width, trayY() - 16, line, hidden > 0 || street.tooLong());
    }

    private void footprint(GuiGraphics g, BlockPos at, int fx, int fz, int line) {
        int x0 = at.getX() - fx / 2, z0 = at.getZ() - fz / 2;
        double y = at.getY() + 0.05;
        Vec3[] c = {new Vec3(x0, y, z0), new Vec3(x0 + fx, y, z0), new Vec3(x0 + fx, y, z0 + fz), new Vec3(x0, y, z0 + fz)};
        int w = screen.width, h = screen.height;
        for (int i = 0; i < 4; i++) {
            // North, east, south, west. Keep the door on the rotated front.
            int color = i == turns && line != BAD ? DOOR : line;
            Draw.path(g, w, h, c[i], c[(i + 1) % 4], color);
            Draw.path(g, w, h, c[i].add(0, 2, 0), c[(i + 1) % 4].add(0, 2, 0), line);
            Draw.path(g, w, h, c[i], c[i].add(0, 2, 0), line);
        }
        if (line == BAD) {
            double[] p = TacticalView.project(Vec3.atBottomCenterOf(at), w, h);
            if (p != null && p[0] >= 0 && p[0] < w && p[1] >= 0 && p[1] < h)
                TownInk.cross(g, (int) p[0], (int) p[1]);
        }
    }

    private int trayX(int cells) {
        return (screen.width - cells * CELL) / 2 - PAD;
    }

    /** One row above the plan table's tray, so neither hides the other. */
    private int trayY() {
        return TableWindow.trayTop(screen.height, CELL, PAD);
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
        if (!open || !paged() || !contains(x, y) || dy == 0) return false;
        page(dy > 0 ? -1 : 1);
        return true;
    }

    private int cellAt(double x, double y) {
        int cells = shown();
        int x0 = trayX(cells) + PAD, y0 = trayY() + PAD;
        if (y < y0 || y >= y0 + CELL || x < x0 || x >= x0 + cells * CELL) return NONE;
        int i = (int) ((x - x0) / CELL);
        if (i == cells - 1) return book.rows().size();
        if (paged() && (i == 0 || i == cells - 2)) return i == 0 ? PREVIOUS : NEXT;
        return first + i - (paged() ? 1 : 0);
    }

    private void tray(GuiGraphics g, Font font, int mouseX, int mouseY) {
        List<StampNetwork.Row> rows = book.rows();
        int cells = shown(), x0 = trayX(cells), y0 = trayY();
        g.fill(x0, y0, x0 + cells * CELL + PAD * 2, y0 + CELL + PAD * 2, WOOD);
        if (paged()) {
            g.drawCenteredString(font, "‹", x0 + PAD + 10, y0 + PAD + 6, first > 0 ? PICKED : DIM);
            g.drawCenteredString(font, "›", x0 + PAD + (cells - 2) * CELL + 10, y0 + PAD + 6, PICKED);
        }
        for (int i = 0; i < slots(); i++) {
            StampNetwork.Row r = rows.get(first + i);
            int cx = x0 + PAD + (i + (paged() ? 1 : 0)) * CELL, cy = y0 + PAD;
            g.fill(cx + 1, cy + 1, cx + CELL - 1, cy + CELL - 1, r.id().equals(picked) ? PICKED : r.material(timber).gaps().getFirst() > 0 ? SHORT : PARCHMENT);
            ItemStack stack = icon(r);
            g.renderItem(stack, cx + 2, cy + 2);
            if (r.material(timber).gaps().getFirst() > 0) {
                g.fill(cx + 12, cy + 12, cx + 19, cy + 19, 0xFF541E19);
                g.fill(cx + 13, cy + 15, cx + 18, cy + 16, 0xFFFFE7BB);
            }
            if (r.id().equals(picked)) g.renderOutline(cx, cy, CELL, CELL, PICKED);
        }
        int ox = x0 + PAD + (cells - 1) * CELL, oy = y0 + PAD;
        g.fill(ox + 1, oy + 1, ox + CELL - 1, oy + CELL - 1, outlining ? PICKED : PARCHMENT);
        g.renderItem(new ItemStack(Items.MAP), ox + 2, oy + 2);
        if (capturing) {
            String key = corner == null ? "screen.exile_command.capture_first" : "screen.exile_command.capture_second";
            g.drawCenteredString(font, Component.translatable(key), screen.width / 2, y0 - 10, DIM);
        } else if (!book.town()) {
            String key = "screen.exile_command.stamp_no_town";
            g.drawCenteredString(font, Component.translatable(key), screen.width / 2, y0 - 10, DIM);
        }
        int hovered = cellAt(mouseX, mouseY);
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

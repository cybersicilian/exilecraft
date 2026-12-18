package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.BuildNetwork;
import com.cybersicilian.exile_command.net.StampNetwork;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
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
 * the stores (the template stays picked, so a row of houses is a click each), and right-click or Esc puts it down.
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
    /** Quarter turns clockwise from the template's own facing (door north). */
    private int turns;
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
        if (TacticalView.active) book = msg;
    }

    /** The view closed: forget the town's templates. */
    static void end() {
        book = StampNetwork.Book.NONE;
    }

    void drop() {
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

    boolean key(int key) {
        if (key == GLFW.GLFW_KEY_N) {
            open = !open;
            if (open) {
                screen.plans.open = false;
                screen.plans.drop();
                send("", BlockPos.ZERO);
            } else {
                drop();
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_C && open) {
            capturing = !capturing;
            outlining = false;
            corner = null;
            picked = null;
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
        int cell = open ? cellAt(x, y) : NONE;
        if (cell != NONE) {
            if (button == 0 && cell == book.rows().size()) {
                boolean on = !outlining;
                drop();
                outlining = on;
                screen.input.armed = null;
                screen.plans.drop();
                screen.districts.drop();
            } else if (button == 0 && cell < book.rows().size()) {
                outlining = false;
                corner = null;
                String id = book.rows().get(cell).id();
                picked = id.equals(picked) ? null : id;
                screen.input.armed = null;
                screen.plans.drop();
                screen.districts.drop();
            }
            return true;
        }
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
        BlockPos at = screen.input.groundAt(x, y);
        if (at != null) {
            send(picked, at);
            screen.mark(Vec3.atBottomCenterOf(at).add(0, 0.05, 0), PICKED);
        }
        return true;
    }

    /** A right click (not a camera turn) puts the template down; false when it isn't the tray's. */
    boolean released(double x, double y, int button) {
        if (button == 1 && (picked != null || outlining) && !screen.input.turned()) {
            drop();
            return true;
        }
        return false;
    }

    boolean contains(double x, double y) {
        return open && cellAt(x, y) != NONE;
    }

    @Nullable
    private StampNetwork.Row pickedRow() {
        for (StampNetwork.Row r : book.rows()) if (r.id().equals(picked)) return r;
        return null;
    }

    // --- drawing ---

    void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        StampNetwork.Row row = pickedRow();
        if (row == null && picked != null) picked = null; // the template left the book
        if (row != null) {
            if (!contains(mouseX, mouseY)) ghost(g, row, mouseX, mouseY);
            g.drawCenteredString(font, Component.translatable("screen.exile_command.stamp_hint", name(row.id())),
                    screen.width / 2, screen.height / 2 + 12, PICKED);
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
    private void ghost(GuiGraphics g, StampNetwork.Row row, int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getInstance();
        BlockPos at = screen.input.groundAt(mouseX, mouseY);
        if (mc.level == null || at == null) return;
        boolean quarter = turns % 2 == 1;
        int fx = quarter ? row.depth() : row.width(), fz = quarter ? row.width() : row.depth();
        int x0 = at.getX() - fx / 2, z0 = at.getZ() - fz / 2;
        double y = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) + 0.05;
        Vec3[] c = {new Vec3(x0, y, z0), new Vec3(x0 + fx, y, z0), new Vec3(x0 + fx, y, z0 + fz), new Vec3(x0, y, z0 + fz)};
        int w = screen.width, h = screen.height;
        for (int i = 0; i < 4; i++) {
            // Sides north, east, south, west in order; the door side is the one the turns carry north to.
            int color = i == turns ? DOOR : GHOST;
            Draw.path(g, w, h, c[i], c[(i + 1) % 4], color);
            Draw.path(g, w, h, c[i].add(0, 2, 0), c[(i + 1) % 4].add(0, 2, 0), GHOST);
            Draw.path(g, w, h, c[i], c[i].add(0, 2, 0), GHOST);
        }
    }

    private int trayX(int cells) {
        return (screen.width - cells * CELL) / 2 - PAD;
    }

    /** One row above the plan table's tray, so neither hides the other. */
    private int trayY() {
        return screen.height - (CELL + PAD * 2) * 2 - 10;
    }

    private int cellAt(double x, double y) {
        int cells = book.rows().size() + 1;
        int x0 = trayX(cells) + PAD, y0 = trayY() + PAD;
        if (y < y0 || y >= y0 + CELL || x < x0 || x >= x0 + cells * CELL) return NONE;
        return (int) ((x - x0) / CELL);
    }

    private void tray(GuiGraphics g, Font font, int mouseX, int mouseY) {
        List<StampNetwork.Row> rows = book.rows();
        int cells = rows.size() + 1, x0 = trayX(cells), y0 = trayY();
        g.fill(x0, y0, x0 + cells * CELL + PAD * 2, y0 + CELL + PAD * 2, WOOD);
        for (int i = 0; i < rows.size(); i++) {
            StampNetwork.Row r = rows.get(i);
            int cx = x0 + PAD + i * CELL, cy = y0 + PAD;
            g.fill(cx + 1, cy + 1, cx + CELL - 1, cy + CELL - 1, r.id().equals(picked) ? PICKED : r.lacking() > 0 ? SHORT : PARCHMENT);
            ItemStack stack = icon(r);
            g.renderItem(stack, cx + 2, cy + 2);
            if (r.lacking() > 0) g.renderItemDecorations(font, stack, cx + 2, cy + 2, "-" + r.lacking());
        }
        int ox = x0 + PAD + rows.size() * CELL, oy = y0 + PAD;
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
        if (hovered != NONE && hovered < rows.size()) {
            StampNetwork.Row r = rows.get(hovered);
            List<Component> tip = new ArrayList<>();
            tip.add(name(r.id()));
            tip.add(Component.translatable("screen.exile_command.stamp_size", r.width(), r.depth()));
            tip.add(r.lacking() > 0 ? Component.translatable("screen.exile_command.stamp_lacking", r.lacking())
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
    private static Component name(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? Component.literal(id) : Component.translatable("blueprint." + rl.getNamespace() + "." + rl.getPath().replace('/', '.'));
    }
}

package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile.rules.command.Facing;
import com.cybersicilian.exile.rules.command.WallPlan;
import com.cybersicilian.exile_command.net.CommandNetwork;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The plan table (docs/plans/command-post-rts.md): C lays a wooden tray along the foot of the view holding the blocks
 * the stores near the post have, each an icon on parchment with its count, a peg for the wall's height and a turn peg
 * (or R while a block is picked) for which way its pieces face: a door, gate or stair starts across the line it is
 * dragged along and turns a quarter on each click. Pick a block, then drag on the ground: the wall's outline follows
 * the cursor, and letting go plans it for the menders to raise from the stores. Shift-drag strikes plans off along the
 * line; right-click or Esc puts the block down. Planned spots show as gold outlines whether the tray is open or not,
 * so a plan never drops out of sight.
 */
final class PlanTool {
    private static final int CELL = 20, PAD = 3, NONE = -1;
    private static final int WOOD = 0xE0402A18, PARCHMENT = 0xF0E8D8B0, PICKED = 0xFFFFD27F, INK = 0xFF3A2A18,
            PLANNED = 0xC0FFD27F, PICKED_INK = 0xFFB0302A, PREVIEW = 0xE07FD4FF, ERASE = 0xE0FF5555;

    private final TacticalScreen screen;
    /** The tray is out (C). */
    boolean open;
    /** The block picked from the tray, by item id; null while none is. */
    @Nullable ResourceLocation picked;
    int height = WallPlan.DEFAULT_HEIGHT;
    /** The turn peg: quarter turns on from across the dragged line ({@link Facing#along}). */
    int turns;
    @Nullable private BlockPos dragFrom;
    private boolean erasing;

    PlanTool(TacticalScreen screen) {
        this.screen = screen;
    }

    /** Puts the picked block down (another order was armed, or the tray closed). */
    void drop() {
        picked = null;
        dragFrom = null;
    }

    boolean key(int key) {
        if (key == GLFW.GLFW_KEY_C) {
            open = !open;
            if (!open) drop();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && picked != null) {
            drop();
            return true;
        }
        if (key == GLFW.GLFW_KEY_R && picked != null) { // R turns the piece while one is picked, else it releases units
            turns = Facing.next(turns);
            return true;
        }
        return false;
    }

    /** A press on the tray, or the start of a drag on the ground with a block picked; false when it isn't the table's. */
    boolean click(double x, double y, int button) {
        int cell = open ? cellAt(x, y) : NONE;
        if (cell != NONE) {
            List<ResourceLocation> blocks = List.copyOf(UnitBook.palette().keySet());
            if (cell == blocks.size()) {
                height = WallPlan.nextHeight(height);
            } else if (cell == blocks.size() + 1) {
                turns = Facing.next(turns);
            } else if (button == 0) {
                picked = blocks.get(cell).equals(picked) ? null : blocks.get(cell);
                screen.input.armed = null;
                screen.districts.drop();
                screen.stamps.drop();
            }
            return true;
        }
        if (picked == null || button != 0) return false;
        dragFrom = screen.input.groundAt(x, y);
        erasing = Screen.hasShiftDown();
        return true;
    }

    /** The end of a drag (plans the wall) or a right click (puts the block down); false when it isn't the table's. */
    boolean released(double x, double y, int button) {
        if (button == 0 && dragFrom != null) {
            BlockPos to = screen.input.groundAt(x, y);
            if (to == null) to = dragFrom;
            if (picked != null && Minecraft.getInstance().getConnection() != null) {
                PacketDistributor.sendToServer(new CommandNetwork.PlanWall(dragFrom, to, height, turns, picked, erasing));
                screen.mark(Vec3.atBottomCenterOf(to).add(0, 0.05, 0), erasing ? ERASE : PICKED);
            }
            dragFrom = null;
            return true;
        }
        if (button == 1 && picked != null && !screen.input.turned()) {
            drop();
            return true;
        }
        return false;
    }

    /** Whether the cursor is over the tray, so no unit under it is hovered. */
    boolean contains(double x, double y) {
        return open && cellAt(x, y) != NONE;
    }

    // --- drawing ---

    void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        planned(g);
        if (picked != null && !contains(mouseX, mouseY)) preview(g, mouseX, mouseY);
        if (picked != null) {
            Component name = BuiltInRegistries.ITEM.get(picked).getDescription();
            g.drawCenteredString(font, Component.translatable(erasingNow() ? "screen.exile_command.plan_erase" : "screen.exile_command.plan_hint",
                    name, height), screen.width / 2, screen.height / 2 + 12, 0xFFFFD27F);
        }
        if (open) tray(g, font, mouseX, mouseY);
    }

    private boolean erasingNow() {
        return dragFrom != null ? erasing : Screen.hasShiftDown();
    }

    /** Gold outlines round every planned column the server sent, from its lowest planned block to its highest. */
    private void planned(GuiGraphics g) {
        Map<Long, int[]> columns = new HashMap<>();
        for (BlockPos p : UnitBook.spots()) {
            long key = BlockPos.asLong(p.getX(), 0, p.getZ());
            int[] span = columns.computeIfAbsent(key, k -> new int[] {p.getY(), p.getY()});
            span[0] = Math.min(span[0], p.getY());
            span[1] = Math.max(span[1], p.getY());
        }
        columns.forEach((key, span) -> box(g, BlockPos.getX(key), span[0], BlockPos.getZ(key), span[1] + 1 - span[0], PLANNED));
    }

    /** The wall the drag would plan (or the plans it would strike off), standing on the ground as the client sees it. */
    private void preview(GuiGraphics g, int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getInstance();
        BlockPos to = screen.input.groundAt(mouseX, mouseY);
        if (mc.level == null || to == null) return;
        BlockPos from = dragFrom != null ? dragFrom : to;
        boolean erase = erasingNow();
        // A door is one piece a column, two blocks tall, whatever the height peg says (as the server plans it).
        int tall = picked != null && BuiltInRegistries.ITEM.get(picked) instanceof net.minecraft.world.item.BlockItem b
                && b.getBlock().defaultBlockState().hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF)
                ? 2 : height;
        for (WallPlan.Column c : WallPlan.line(from.getX(), from.getZ(), to.getX(), to.getZ())) {
            int ground = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, c.x(), c.z());
            if (!screen.land.contains(c.x() + 0.5, c.z() + 0.5)) continue;
            box(g, c.x(), ground, c.z(), erase ? 1 : tall, erase ? ERASE : PREVIEW);
        }
    }

    /** A dotted box over the column at ({@code x}, {@code z}) from {@code y}, {@code tall} blocks high. */
    private void box(GuiGraphics g, int x, int y, int z, int tall, int color) {
        int w = screen.width, h = screen.height;
        Vec3[] low = {new Vec3(x, y, z), new Vec3(x + 1, y, z), new Vec3(x + 1, y, z + 1), new Vec3(x, y, z + 1)};
        for (int i = 0; i < 4; i++) {
            Vec3 a = low[i], b = low[(i + 1) % 4];
            Draw.path(g, w, h, a, b, color);
            Draw.path(g, w, h, a.add(0, tall, 0), b.add(0, tall, 0), color);
            Draw.path(g, w, h, a, a.add(0, tall, 0), color);
        }
    }

    // --- the tray ---

    private int trayX(int cells) {
        return (screen.width - cells * CELL) / 2 - PAD;
    }

    private int trayY() {
        return screen.height - CELL - PAD * 2 - 6;
    }

    /** The cell under (x, y): a block's index, the height peg (one past the blocks), the turn peg (two past), or {@link #NONE}. */
    private int cellAt(double x, double y) {
        int cells = UnitBook.palette().size() + 2;
        int x0 = trayX(cells) + PAD, y0 = trayY() + PAD;
        if (y < y0 || y >= y0 + CELL || x < x0 || x >= x0 + cells * CELL) return NONE;
        return (int) ((x - x0) / CELL);
    }

    private void tray(GuiGraphics g, Font font, int mouseX, int mouseY) {
        List<Map.Entry<ResourceLocation, Integer>> blocks = new ArrayList<>(UnitBook.palette().entrySet());
        int cells = blocks.size() + 2, x0 = trayX(cells), y0 = trayY();
        g.fill(x0, y0, x0 + cells * CELL + PAD * 2, y0 + CELL + PAD * 2, WOOD);
        int hovered = cellAt(mouseX, mouseY);
        for (int i = 0; i < blocks.size(); i++) {
            int cx = x0 + PAD + i * CELL, cy = y0 + PAD;
            ResourceLocation id = blocks.get(i).getKey();
            g.fill(cx + 1, cy + 1, cx + CELL - 1, cy + CELL - 1, id.equals(picked) ? PICKED : PARCHMENT);
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
            g.renderItem(stack, cx + 2, cy + 2);
            g.renderItemDecorations(font, stack, cx + 2, cy + 2, count(blocks.get(i).getValue()));
        }
        // The height peg: a little wall of as many courses as the planned wall, and its number.
        int px = x0 + PAD + blocks.size() * CELL, py = y0 + PAD;
        g.fill(px + 1, py + 1, px + CELL - 1, py + CELL - 1, PARCHMENT);
        for (int c = 0; c < height; c++) g.fill(px + 4, py + CELL - 4 - c * 2 - 2, px + 10, py + CELL - 4 - c * 2, INK);
        g.drawString(font, Integer.toString(height), px + 12, py + 6, INK, false);
        turnPeg(g, px + CELL, py);
        if (blocks.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("screen.exile_command.plan_empty"), screen.width / 2, y0 - 10, 0xFFFFB070);
        }
        if (hovered == blocks.size()) {
            g.renderComponentTooltip(font, List.of(Component.translatable("screen.exile_command.plan_height", height)), mouseX, mouseY);
        } else if (hovered == blocks.size() + 1) {
            g.renderComponentTooltip(font, List.of(Component.translatable("screen.exile_command.plan_turn",
                    Component.translatable("screen.exile_command.compass." + Facing.compass(turns)))), mouseX, mouseY);
        } else if (hovered != NONE) {
            Map.Entry<ResourceLocation, Integer> e = blocks.get(hovered);
            g.renderComponentTooltip(font, List.of(BuiltInRegistries.ITEM.get(e.getKey()).getDescription(),
                    Component.translatable("screen.exile_command.plan_stores", e.getValue())), mouseX, mouseY);
        }
    }

    /**
     * The turn peg at ({@code x}, {@code y}): a compass rose's needle pointing the way the peg turns pieces past
     * across the line, a quarter on each click (north is up the parchment).
     */
    private void turnPeg(GuiGraphics g, int x, int y) {
        g.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, PARCHMENT);
        int cx = x + CELL / 2, cy = y + CELL / 2;
        g.fill(cx - 1, cy - 1, cx + 1, cy + 1, INK);
        for (int i = 1; i <= 6; i++) {
            int dx = 0, dy = 0;
            switch (Facing.turns(turns)) {
                case 0 -> dy = -i;
                case 1 -> dx = i;
                case 2 -> dy = i;
                default -> dx = -i;
            }
            int c = i >= 5 ? PICKED_INK : INK;
            g.fill(cx + dx - 1, cy + dy - 1, cx + dx + 1, cy + dy + 1, c);
        }
    }

    /** A stack count that fits a cell: 64, 1.2k, 12k. */
    private static String count(int n) {
        if (n < 1000) return Integer.toString(n);
        if (n < 10000) return String.format(java.util.Locale.ROOT, "%.1fk", n / 1000.0);
        return n / 1000 + "k";
    }
}

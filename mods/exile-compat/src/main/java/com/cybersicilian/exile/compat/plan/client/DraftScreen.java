package com.cybersicilian.exile.compat.plan.client;

import static com.cybersicilian.exile.compat.plan.Design.SIDE;
import com.cybersicilian.exile.compat.plan.DesignTransfer;
import java.util.HashMap;
import java.util.Map;
import static com.cybersicilian.exile.compat.plan.client.PlanPreview.text;

import com.cybersicilian.exile.compat.plan.Design;
import com.cybersicilian.exile.compat.plan.PlanNetwork;
import com.cybersicilian.exile.compat.plan.PlanNetwork.Action;
import com.cybersicilian.exile_core.ledger.client.LedgerClient;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Paint from the hotbar. Each stroke is one undo, and the previous layer shows through empty cells. */
final class DraftScreen extends Screen {
    private final GlobalPos bench;
    private final Design original;
    private static final int VIEW = 16;
    private static final int AREA = SIDE * SIDE;
    private final ItemStack[] icons = new ItemStack[Design.COLORS + 256];
    private final List<net.minecraft.resources.ResourceLocation> hotbar = new ArrayList<>();
    private final ArrayDeque<Map<Integer, Character>> undo = new ArrayDeque<>();
    private final char[][] grid = new char[Design.HEIGHT][];
    private int left, north, count;
    private char brush = ' ';
    private int x, y, panel, unit, layer;
    private EditBox name;
    private Button save, back, next, revert;
    private Component error;
    private boolean pending, painting;
    private long timeout;

    DraftScreen(GlobalPos bench, Design original) {
        super(text("title"));
        this.bench = bench;
        this.original = original;
        if (original == null) return;
        for (int i = 0; i < original.states().size(); i++)
            icons[Design.symbol(i)] = new ItemStack(original.states().get(i).getBlock());
        original.visit((x, y, z, key) -> put(offset(x, y, z), key));
    }

    private static int offset(int x, int y, int z) { return y * AREA + z * SIDE + x; }

    private char get(int at) {
        var values = grid[at / AREA];
        return values == null ? ' ' : values[at % AREA];
    }

    private void put(int at, char value) {
        char prior = get(at);
        if (prior == value) return;
        if (prior == ' ') count++;
        if (value == ' ') count--;
        if (grid[at / AREA] == null) {
            grid[at / AREA] = new char[AREA];
            Arrays.fill(grid[at / AREA], ' ');
        }
        grid[at / AREA][at % AREA] = value;
    }

    private void paint(int at, char value) {
        undo.getFirst().putIfAbsent(at, get(at));
        put(at, value);
    }

    private Design edited() {
        int minX = SIDE, minY = Design.HEIGHT, minZ = SIDE, maxX = 0, maxY = 0, maxZ = 0;
        for (int y = 0; y < grid.length; y++) if (grid[y] != null) {
            for (int at = 0; at < AREA; at++) if (grid[y][at] != ' ') {
                minX = Math.min(minX, at % SIDE);
                maxX = Math.max(maxX, at % SIDE);
                minZ = Math.min(minZ, at / SIDE);
                maxZ = Math.max(maxZ, at / SIDE);
                minY = Math.min(minY, y);
                maxY = y;
            }
        }
        if (original != null) {
            minX = minY = minZ = 0;
            maxX = Math.max(maxX, original.width() - 1);
            maxY = Math.max(maxY, original.height() - 1);
            maxZ = Math.max(maxZ, original.depth() - 1);
        }
        var builder = new Design.Builder(maxX - minX + 1, maxY - minY + 1, maxZ - minZ + 1);
        for (int y = minY; y <= maxY; y++) if (grid[y] != null)
            for (int z = minZ; z <= maxZ; z++) for (int x = minX; x <= maxX; x++) {
                char c = get(offset(x, y, z));
                if (c == ' ') continue;
                var state = c < 'A' ? ((BlockItem) icons[c].getItem()).getBlock().defaultBlockState() : original.state(c);
                if (!builder.add(x - minX, y - minY, z - minZ, state)) return null;
            }
        return builder.finish(Design.fresh(), name.getValue());
    }

    private Button button(int dx, int dy, int w, Component caption, Runnable action) {
        return addRenderableWidget(Button.builder(caption, b -> action.run()).bounds(panel + dx, y + dy, w, 18).build());
    }

    @Override protected void init() {
        unit = Math.min(22, Math.min((width - 164) / VIEW, (height - 42) / VIEW));
        x = (width - unit * VIEW - 148) / 2;
        y = (height - Math.max(unit * VIEW, 192)) / 2;
        panel = x + VIEW * unit + 10;
        if (hotbar.isEmpty()) for (int i = 0; i < 9; i++) {
            var stack = minecraft.player.getInventory().getItem(i);
            hotbar.add(BuiltInRegistries.ITEM.getKey(stack.getItem()));
            if (stack.getItem() instanceof BlockItem item && Design.supported(item.getBlock().defaultBlockState())) {
                icons['!' + i] = stack.copyWithCount(1);
                if (brush == ' ') brush = (char) ('!' + i);
            }
        }
        String label = name == null ? original == null ? "" : original.name() : name.getValue();
        name = addRenderableWidget(new EditBox(font, panel, y, 138, 18, text("name")));
        name.setMaxLength(Design.NAME);
        name.setHint(text("name"));
        name.setValue(label);
        back = button(0, 24, 23, Component.literal("◀"), () -> layer--);
        next = button(115, 24, 23, Component.literal("▶"), () -> layer++);
        revert = button(0, 99, 67, text("undo"), () -> { if (!undo.isEmpty()) undo.pop().forEach(this::put); });
        button(71, 99, 67, text("erase"), () -> brush = ' ');
        save = button(0, 123, 138, text("save"), () -> submit(false));
        int row = unit * VIEW + 2;
        button(x - panel, row, 19, Component.literal("◀"), () -> left = Math.max(0, left - VIEW));
        button(x - panel + 20, row, 19, Component.literal("▶"), () -> left = Math.min(SIDE - VIEW, left + VIEW));
        button(x - panel + VIEW * unit - 39, row, 19, Component.literal("▲"), () -> north = Math.max(0, north - VIEW));
        button(x - panel + VIEW * unit - 19, row, 19, Component.literal("▼"), () -> north = Math.min(SIDE - VIEW, north + VIEW));
        if (original != null) button(0, 145, 138, text("delete"), () -> minecraft.setScreen(
                new ConfirmScreen(confirmed -> {
                    minecraft.setScreen(this);
                    if (confirmed) submit(true);
                }, text("delete"), text("remove", original.name()))));
    }

    void error(Component message) { pending = false; error = message; }

    private void submit(boolean remove) {
        if (pending) return;
        pending = true;
        timeout = net.minecraft.Util.getMillis() + 30000;
        if (remove) {
            PacketDistributor.sendToServer(new PlanNetwork.Request(Action.REMOVE, bench, original.id()));
            return;
        }
        Design design = edited();
        if (design == null) { error(text("too_large")); return; }
        DesignTransfer.upload(DesignTransfer.Mode.SAVE, bench, original == null ? PlanNetwork.NONE : original.id(),
                design, part -> PacketDistributor.sendToServer(part));
    }

    @Override public void onClose() {
        if (pending) return;
        if (!undo.isEmpty() || !name.getValue().equals(original == null ? "" : original.name())) {
            minecraft.setScreen(new ConfirmScreen(discard -> {
                if (discard) leave();
                else minecraft.setScreen(this);
            }, title, text("discard")));
        } else leave();
    }

    private void leave() { LedgerClient.openBlueprint(original == null ? null : original.id()); }

    @Override public boolean isPauseScreen() { return false; }

    private int cell(double mx, double my) {
        if (mx < x || my < y || mx >= x + unit * VIEW || my >= y + unit * VIEW) return -1;
        return offset(left + (int) (mx - x) / unit, layer, north + (int) (my - y) / unit);
    }

    private int slot(double mx, double my) {
        if (mx < panel || mx >= panel + 110 || my < y + 49 || my >= y + 93) return -1;
        int i = (int) (mx - panel) / 22 + 5 * ((int) (my - y - 49) / 22);
        return i < 9 ? i : -1;
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        painting = false;
        if (pending) return true;
        int i = slot(mx, my), at = cell(mx, my);
        if (i >= 0 && icons['!' + i] != null) {
            brush = (char) ('!' + i);
            return true;
        }
        if (at < 0) return super.mouseClicked(mx, my, button);
        setFocused(null);
        if (button == 2) brush = get(at);
        else {
            painting = true;
            if (undo.size() >= 32) undo.removeLast();
            undo.push(new HashMap<>());
            paint(at, button == 1 ? ' ' : brush);
            error = null;
        }
        return true;
    }

    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        int at = cell(mx, my);
        if (!pending && painting && at >= 0 && button < 2) {
            paint(at, button == 1 ? ' ' : brush);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    private void icon(GuiGraphics g, char c, int left, int top, int size) {
        if (icons[c] == null) return;
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(size / 16f, size / 16f, 1);
        g.renderItem(icons[c], 0, 0);
        g.pose().popPose();
    }

    @Override public void render(GuiGraphics g, int mx, int my, float dt) {
        if (pending && net.minecraft.Util.getMillis() >= timeout) error(text("timeout"));
        save.active = !pending && count > 0;
        back.active = layer > 0;
        next.active = layer < Design.HEIGHT - 1;
        revert.active = !undo.isEmpty();
        super.render(g, mx, my, dt);
        g.drawString(font, title, x, y - 13, 0xFFEBD6A4);
        g.drawCenteredString(font, text("layer", layer + 1, Design.HEIGHT), panel + 69, y + 29, 0xFFFFFFFF);
        int hovered = cell(mx, my), slot = slot(mx, my);
        for (int z = 0; z < VIEW; z++) for (int col = 0; col < VIEW; col++) {
            int at = offset(this.left + col, layer, north + z), left = x + col * unit, top = y + z * unit;
            int shade = at == hovered ? 0xFF509DAF : layer > 0 && get(at - AREA) != ' ' ? 0xFF44627A : 0xFF1C364D;
            g.fill(left, top, left + unit - 1, top + unit - 1, shade);
            icon(g, get(at), left, top, unit - 1);
        }
        for (int i = 0; i < 9; i++) {
            int left = panel + (i % 5) * 22, top = y + 49 + (i / 5) * 22;
            char c = (char) ('!' + i);
            g.fill(left, top, left + 20, top + 20, brush == c ? 0xFFEAC478 : 0xFF1C364D);
            icon(g, c, left + 2, top + 2, 16);
        }
        icon(g, brush, panel + 115, y + 52, 18);
        g.drawCenteredString(font, Component.literal("▼ " + (left + 1) + ", " + (north + 1)), x + VIEW * unit / 2, y + VIEW * unit + 7, 0xFFEBD6A4);
        g.drawWordWrap(font, error == null ? text("help") : error, panel, y + 167, 138, error == null ? 0xFFEBD6A4 : 0xFFFF9988);
        char key = slot >= 0 ? (char) ('!' + slot) : hovered >= 0 ? get(hovered) : ' ';
        if (icons[key] != null) g.renderTooltip(font, icons[key], mx, my);
    }
}

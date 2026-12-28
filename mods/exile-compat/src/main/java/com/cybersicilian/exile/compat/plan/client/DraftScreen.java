package com.cybersicilian.exile.compat.plan.client;

import static com.cybersicilian.exile.compat.plan.Design.SIDE;
import static com.cybersicilian.exile.compat.plan.PlanNetwork.offset;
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
    private final ItemStack[] icons = new ItemStack[128];
    private final List<net.minecraft.resources.ResourceLocation> hotbar = new ArrayList<>();
    private final ArrayDeque<char[]> undo = new ArrayDeque<>();
    private char[] grid = new char[Design.VOLUME];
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
        Arrays.fill(grid, ' ');
        if (original == null) return;
        for (int i = 0; i < original.states().size(); i++)
            icons[Design.SYMBOLS.charAt(i)] = new ItemStack(original.states().get(i).getBlock());
        for (int h = 0; h < original.height(); h++) for (int z = 0; z < original.depth(); z++)
            original.cells().getChars((h * original.depth() + z) * original.width(),
                    (h * original.depth() + z + 1) * original.width(), grid, offset(0, h, z));
    }

    private Button button(int dx, int dy, int w, Component caption, Runnable action) {
        return addRenderableWidget(Button.builder(caption, b -> action.run()).bounds(panel + dx, y + dy, w, 18).build());
    }

    @Override protected void init() {
        unit = Math.min(22, Math.min((width - 164) / SIDE, (height - 42) / SIDE));
        x = (width - unit * SIDE - 148) / 2;
        y = (height - Math.max(unit * SIDE, 192)) / 2;
        panel = x + SIDE * unit + 10;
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
        revert = button(0, 99, 67, text("undo"), () -> { if (!undo.isEmpty()) grid = undo.pop(); });
        button(71, 99, 67, text("erase"), () -> brush = ' ');
        save = button(0, 123, 138, text("save"), () -> submit(Action.SAVE));
        if (original != null) button(0, 145, 138, text("delete"), () -> minecraft.setScreen(
                new ConfirmScreen(confirmed -> {
                    minecraft.setScreen(this);
                    if (confirmed) submit(Action.REMOVE);
                }, text("delete"), text("remove", original.name()))));
    }

    void error(Component message) { pending = false; error = message; }

    private void submit(Action action) {
        if (pending) return;
        pending = true;
        timeout = net.minecraft.Util.getMillis() + 5000;
        PacketDistributor.sendToServer(new PlanNetwork.Request(action, bench, original == null ? PlanNetwork.NONE : original.id(),
                name.getValue(), new String(grid), hotbar));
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
        if (mx < x || my < y || mx >= x + unit * SIDE || my >= y + unit * SIDE) return -1;
        return offset((int) (mx - x) / unit, layer, (int) (my - y) / unit);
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
        if (button == 2) brush = grid[at];
        else {
            painting = true;
            if (undo.size() >= 32) undo.removeLast();
            undo.push(grid.clone());
            grid[at] = button == 1 ? ' ' : brush;
            error = null;
        }
        return true;
    }

    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        int at = cell(mx, my);
        if (!pending && painting && at >= 0 && button < 2) {
            grid[at] = button == 1 ? ' ' : brush;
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
        save.active = !pending && !new String(grid).isBlank();
        back.active = layer > 0;
        next.active = layer < SIDE - 1;
        revert.active = !undo.isEmpty();
        super.render(g, mx, my, dt);
        g.drawString(font, title, x, y - 13, 0xFFEBD6A4);
        g.drawCenteredString(font, text("layer", layer + 1, SIDE), panel + 69, y + 29, 0xFFFFFFFF);
        int hovered = cell(mx, my), slot = slot(mx, my);
        for (int z = 0; z < SIDE; z++) for (int col = 0; col < SIDE; col++) {
            int at = offset(col, layer, z), left = x + col * unit, top = y + z * unit;
            int shade = at == hovered ? 0xFF509DAF : layer > 0 && grid[at - SIDE * SIDE] != ' ' ? 0xFF44627A : 0xFF1C364D;
            g.fill(left, top, left + unit - 1, top + unit - 1, shade);
            icon(g, grid[at], left, top, unit - 1);
        }
        for (int i = 0; i < 9; i++) {
            int left = panel + (i % 5) * 22, top = y + 49 + (i / 5) * 22;
            char c = (char) ('!' + i);
            g.fill(left, top, left + 20, top + 20, brush == c ? 0xFFEAC478 : 0xFF1C364D);
            icon(g, c, left + 2, top + 2, 16);
        }
        icon(g, brush, panel + 115, y + 52, 18);
        g.drawCenteredString(font, text("front"), x + SIDE * unit / 2, y + SIDE * unit + 3, 0xFFEBD6A4);
        g.drawWordWrap(font, error == null ? text("help") : error, panel, y + 167, 138, error == null ? 0xFFEBD6A4 : 0xFFFF9988);
        char key = slot >= 0 ? (char) ('!' + slot) : hovered >= 0 ? grid[hovered] : ' ';
        if (icons[key] != null) g.renderTooltip(font, icons[key], mx, my);
    }
}

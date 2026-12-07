package com.cybersicilian.exile.compat.plan.client;

import com.cybersicilian.exile.compat.plan.PlanNetwork;
import com.cybersicilian.exile_core.ledger.client.ListSearch;
import com.projectreddog.minetorio.blueprint.BlueprintCode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The plan's page picker (#2429, docs/multiblocks.md § Plans): every multiblock a plan can show in a searchable table
 * (name, act, size, blocks) beside MineTorio's 3D preview of the row under the mouse, else the chosen one. One click on
 * a row turns the plan to it. "Copy as blueprint code" puts the chosen page's MineTorio import string on the clipboard,
 * for a blueprint book or the library at Act 6.
 */
public final class PlanPicker extends Screen {
    private static final int ROW = 12, PAD = 6, NAME_W = 150, ACT_W = 30, SIZE_W = 58, BLOCKS_W = 44;
    private static final int TABLE_W = NAME_W + ACT_W + SIZE_W + BLOCKS_W, PREVIEW_W = 180;
    private static final int BG = 0xE0101418, HEAD = 0xD0202830, PICKED = 0x6055FF55, HOVER = 0x30FFFFFF;
    private static final int TEXT = 0xFFE8E8E8, DIM = 0xFFA0A0A0, GOLD = 0xFFFFD27F;

    private final List<PlanNetwork.Row> rows;
    @Nullable private ResourceLocation chosen;
    private final ListSearch<PlanNetwork.Row> search;
    private final List<Box> boxes = new ArrayList<>();
    private int scroll;
    private Button copy;

    private record Box(int x, int y, int w, int h, Runnable click, @Nullable List<Component> tip) {
        boolean holds(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private PlanPicker(PlanNetwork.Rows msg) {
        super(Component.translatable("screen.exile_compat.plan_picker"));
        this.rows = msg.rows();
        this.chosen = msg.current().orElse(null);
        this.search = new ListSearch<>(Component.translatable("screen.exile_compat.plan_picker.search"),
                r -> r.name().getString() + " " + r.id(), 1) {
            @Override
            protected void changed() {
                super.changed();
                scroll = 0;
            }
        };
        search.inked(new ListSearch.Ink(TEXT, DIM, GOLD, 0xFF404850, 0xFF202830));   // light ink on the dark panel
    }

    public static void open(PlanNetwork.Rows msg) {
        Minecraft.getInstance().setScreen(new PlanPicker(msg));
    }

    private int left() { return (width - TABLE_W - PREVIEW_W - PAD * 3) / 2; }

    private int top() { return 30; }

    private int listTop() { return top() + 18 + ROW; }

    private int visible() { return Math.max(1, (height - listTop() - 40) / ROW); }

    @Override
    protected void init() {
        int x = left() + TABLE_W + PAD * 2;
        copy = addRenderableWidget(Button.builder(Component.translatable("screen.exile_compat.plan_picker.copy"), b -> copyCode())
                .bounds(x, height - 34, PREVIEW_W, 20).build());
        copy.active = row(chosen).isPresent();
    }

    private Optional<PlanNetwork.Row> row(@Nullable ResourceLocation id) {
        return id == null ? Optional.empty() : rows.stream().filter(r -> r.id().equals(id)).findFirst();
    }

    private void copyCode() {
        row(chosen).ifPresent(r -> {
            Minecraft.getInstance().keyboardHandler.setClipboard(BlueprintCode.of(r.page()));
            copy.setMessage(Component.translatable("screen.exile_compat.plan_picker.copied"));
        });
    }

    private void choose(PlanNetwork.Row r) {
        chosen = r.id();
        copy.active = true;
        copy.setMessage(Component.translatable("screen.exile_compat.plan_picker.copy"));
        if (Minecraft.getInstance().getConnection() != null) PacketDistributor.sendToServer(new PlanNetwork.Choose(r.id()));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        boxes.clear();
        int x = left(), y = top();
        g.fill(x - PAD, y - PAD, x + TABLE_W + PAD, height - 30, BG);
        g.drawString(font, title, x, y - 2, GOLD);
        search.draw(g, font, x, y + 10, TABLE_W, rows, List.of(), (bx, by, bw, bh, click, tip) -> boxes.add(new Box(bx, by, bw, bh, click, tip)));
        int head = listTop() - ROW;
        g.fill(x - PAD, head, x + TABLE_W + PAD, head + ROW, HEAD);
        String[] heads = {"name", "act", "size", "blocks"};
        int[] widths = {NAME_W, ACT_W, SIZE_W, BLOCKS_W};
        int cx = x;
        for (int i = 0; i < heads.length; i++) {
            g.drawString(font, Component.translatable("screen.exile_compat.plan_picker." + heads[i]), cx, head + 2, GOLD);
            cx += widths[i];
        }
        List<PlanNetwork.Row> kept = search.kept();
        scroll = Math.max(0, Math.min(scroll, kept.size() - visible()));
        PlanNetwork.Row hovered = null;
        for (int i = 0; i < Math.min(visible(), kept.size() - scroll); i++) {
            PlanNetwork.Row r = kept.get(scroll + i);
            int ry = listTop() + i * ROW;
            boolean over = mx >= x - PAD && mx < x + TABLE_W + PAD && my >= ry && my < ry + ROW;
            if (r.id().equals(chosen)) g.fill(x - PAD, ry, x + TABLE_W + PAD, ry + ROW, PICKED);
            else if (over) g.fill(x - PAD, ry, x + TABLE_W + PAD, ry + ROW, HOVER);
            if (over) hovered = r;
            g.drawString(font, font.plainSubstrByWidth(r.name().getString(), NAME_W - 4), x, ry + 2, TEXT);
            g.drawString(font, Integer.toString(r.act()), x + NAME_W, ry + 2, DIM);
            g.drawString(font, r.sizeX() + "×" + r.sizeY() + "×" + r.sizeZ(), x + NAME_W + ACT_W, ry + 2, TEXT);
            g.drawString(font, Integer.toString(r.blocks()), x + NAME_W + ACT_W + SIZE_W, ry + 2, TEXT);
            boxes.add(new Box(x - PAD, ry, TABLE_W + PAD * 2, ROW, () -> choose(r), null));
        }
        if (kept.isEmpty()) g.drawString(font, Component.translatable("screen.exile_compat.plan_picker.none"), x, listTop() + 2, DIM);
        preview(g, hovered != null ? Optional.of(hovered) : row(chosen));
        for (Box b : boxes) {
            if (b.tip() != null && b.holds(mx, my)) g.renderComponentTooltip(font, b.tip(), mx, my);
        }
    }

    /** MineTorio's 3D preview of a page, as the plan's tooltip draws it, with the page's name over it. */
    private void preview(GuiGraphics g, Optional<PlanNetwork.Row> shown) {
        int x = left() + TABLE_W + PAD * 2, y = top();
        g.fill(x - PAD, y - PAD, x + PREVIEW_W + PAD, height - 38, BG);
        if (shown.isEmpty()) return;
        g.drawString(font, font.plainSubstrByWidth(shown.get().name().getString(), PREVIEW_W), x, y - 2, GOLD);
        Optional<TooltipComponent> image = PlanPreview.of(shown.get().page());
        if (image.isEmpty()) return;
        ClientTooltipComponent c = ClientTooltipComponent.create(image.get());
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        c.renderImage(font, x + Math.max(0, (PREVIEW_W - c.getWidth(font)) / 2), y + 14, g);
        g.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        search.focus(false);
        for (Box b : List.copyOf(boxes)) {
            if (b.holds(mx, my)) {
                b.click().run();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll = Math.max(0, scroll - (int) Math.signum(dy));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return search.keyPressed(key, scan, modifiers) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        return search.charTyped(c, modifiers) || super.charTyped(c, modifiers);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}

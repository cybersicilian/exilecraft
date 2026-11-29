package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.storage.StockpilePayloads;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The stake's view of its stockpile: every kind of block standing in it, with its count, most first. A list needs a
 * menu, so this is one, styled like the recipe-card rack (wood and parchment, not a chest). Kinds with one on top
 * can be lifted off: click takes one, shift-click a stack, and the block leaves the world from the top of the pile.
 * Kinds that are all buried under other blocks are dimmed and cannot be taken from here. Nothing is put in through
 * the view: you stock a stockpile by setting blocks down in it.
 */
public final class StockpileScreen extends Screen {
    private static final int CELL = 22, COLS = 9, ROWS = 4;
    private static final int PANEL = 0xF0231A12, TRIM = 0xFF9A7A3A, INK = 0xFFE8D8B0, FAINT = 0xFFA89870;
    private static final int LIT = 0xFF6A5232, DIM = 0xFF2E2620, HOVER = 0xFF8C7044;

    /** Art hooks shared with the rack (textures/gui/sprites/rack/*.png); fills until they exist. */
    private static final ResourceLocation PANEL_SPRITE = sprite("panel"), CARD_LIT = sprite("card_lit"),
            CARD_DIM = sprite("card_dim"), CARD_HOVER = sprite("card_hover");

    private static ResourceLocation sprite(String name) {
        return ResourceLocation.fromNamespaceAndPath("exile_core", "rack/" + name);
    }

    private static boolean has(ResourceLocation id) {
        return !Minecraft.getInstance().getGuiSprites().getSprite(id).contents().name().equals(MissingTextureAtlasSprite.getLocation());
    }

    private StockpilePayloads.View view;
    private int scroll, left, top, w, h;

    StockpileScreen(StockpilePayloads.View view) {
        super(Component.translatable("exile_core.stockpile.view.title"));
        this.view = view;
    }

    BlockPos pos() { return view.pos(); }

    void refresh(StockpilePayloads.View next) {
        this.view = next;
        scroll = Mth.clamp(scroll, 0, maxScroll());
    }

    private int maxScroll() { return Math.max(0, (view.entries().size() + COLS - 1) / COLS - ROWS); }

    @Override
    protected void init() {
        w = COLS * CELL + 14;
        h = ROWS * CELL + 54;
        left = (width - w) / 2;
        top = (height - h) / 2;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (has(PANEL_SPRITE)) {
            g.blitSprite(PANEL_SPRITE, left - 2, top - 2, w + 4, h + 4);
        } else {
            g.fill(left - 2, top - 2, left + w + 2, top + h + 2, TRIM);
            g.fill(left, top, left + w, top + h, PANEL);
        }
        List<StockpilePayloads.Entry> entries = view.entries();
        g.drawString(font, title, left + 7, top + 6, INK, false);
        g.drawString(font, Component.translatable("exile_core.stockpile.tally", view.used(), view.capacity(), entries.size()),
                left + 7, top + 17, FAINT, false);
        if (entries.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("exile_core.stockpile.view.empty"), left + w / 2, top + 30 + ROWS * CELL / 2 - 4, FAINT);
        }
        int hovered = cellAt(mouseX, mouseY);
        for (int slot = 0; slot < COLS * ROWS; slot++) {
            int i = (scroll * COLS) + slot;
            if (i >= entries.size()) break;
            StockpilePayloads.Entry e = entries.get(i);
            int x = left + 7 + (slot % COLS) * CELL, y = top + 30 + (slot / COLS) * CELL;
            ResourceLocation card = i == hovered ? CARD_HOVER : e.onTop() ? CARD_LIT : CARD_DIM;
            if (has(card)) g.blitSprite(card, x, y, CELL - 2, CELL - 2);
            else g.fill(x, y, x + CELL - 2, y + CELL - 2, i == hovered ? HOVER : e.onTop() ? LIT : DIM);
            g.renderItem(e.item(), x + 2, y + 2);
            g.renderItemDecorations(font, e.item(), x + 2, y + 2, String.valueOf(e.count()));
            if (!e.onTop()) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 300);
                g.fill(x, y, x + CELL - 2, y + CELL - 2, 0x99000000);
                g.pose().popPose();
            }
        }
        g.drawString(font, Component.translatable("exile_core.stockpile.view.size", view.height(), view.cap()),
                left + 7, top + h - 24, FAINT, false);
        g.drawString(font, Component.translatable("exile_core.stockpile.view.hint"), left + 7, top + h - 13, FAINT, false);
        if (hovered >= 0) {
            StockpilePayloads.Entry e = entries.get(hovered);
            List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, e.item()));
            lines.add(Component.translatable("exile_core.stockpile.view.count", e.count()).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable(e.onTop() ? "exile_core.stockpile.view.on_top" : "exile_core.stockpile.view.buried")
                    .withStyle(e.onTop() ? ChatFormatting.GOLD : ChatFormatting.GRAY));
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
    }

    private int cellAt(double mx, double my) {
        int col = (int) Math.floor((mx - left - 7) / CELL), row = (int) Math.floor((my - top - 30) / CELL);
        if (col < 0 || col >= COLS || row < 0 || row >= ROWS) return -1;
        int i = (scroll + row) * COLS + col;
        return i < view.entries().size() ? i : -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int i = cellAt(mouseX, mouseY);
        if (i < 0) return super.mouseClicked(mouseX, mouseY, button);
        StockpilePayloads.Entry e = view.entries().get(i);
        if (e.onTop()) {
            PacketDistributor.sendToServer(new StockpilePayloads.Take(view.pos(),
                    BuiltInRegistries.ITEM.getKey(e.item().getItem()), hasShiftDown()));
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, maxScroll());
        return true;
    }
}

package com.cybersicilian.exile_core.crafting.client;

import com.cybersicilian.exile_core.crafting.RackPayloads;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The recipe-card rack hanging beside a stump: the cards it can make now, lit, then the ones one ingredient short,
 * dimmed. This is the one menu in crafting, and it only chooses (design: "the menu is for choosing what to make");
 * a pick lays the items out on the stump, where the work happens. Click lays out one set; shift-click as many as
 * you can afford.
 */
public final class RackScreen extends Screen {
    private static final int CARD = 22, COLS = 9, ROWS = 5;
    private static final int PANEL = 0xF0231A12, TRIM = 0xFF9A7A3A, INK = 0xFFE8D8B0, FAINT = 0xFFA89870;
    private static final int LIT = 0xFF6A5232, DIM = 0xFF2E2620, HOVER = 0xFF8C7044;

    /** Art hooks (GUI sprites, textures/gui/sprites/rack/*.png, panel nine-sliced by its .mcmeta); fills until they exist. */
    private static final ResourceLocation PANEL_SPRITE = sprite("panel"), CARD_LIT = sprite("card_lit"),
            CARD_DIM = sprite("card_dim"), CARD_HOVER = sprite("card_hover");

    private static ResourceLocation sprite(String name) {
        return ResourceLocation.fromNamespaceAndPath("exile_core", "rack/" + name);
    }

    private static boolean has(ResourceLocation id) {
        return !Minecraft.getInstance().getGuiSprites().getSprite(id).contents().name().equals(MissingTextureAtlasSprite.getLocation());
    }

    private final BlockPos pos;
    private final List<RackPayloads.Card> cards;
    private int scroll, left, top, w, h;

    RackScreen(RackPayloads.Cards msg) {
        super(Component.translatable("exile_core.crafting.rack.title"));
        this.pos = msg.pos();
        this.cards = msg.cards();
    }

    @Override
    protected void init() {
        w = COLS * CARD + 14;
        h = ROWS * CARD + 42;
        left = (width - w) / 2;
        top = (height - h) / 2;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    /** A plain dim, no blur, so the stump and the hovered card's ghost on it stay in view. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(g);
    }

    @Override
    public void removed() {
        StumpGhost.clear();
        super.removed();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (has(PANEL_SPRITE)) {
            g.blitSprite(PANEL_SPRITE, left - 2, top - 2, w + 4, h + 4);
        } else {
            g.fill(left - 2, top - 2, left + w + 2, top + h + 2, TRIM);
            g.fill(left, top, left + w, top + h, PANEL);
        }
        g.drawString(font, title, left + 7, top + 6, INK, false);
        if (cards.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("exile_core.crafting.rack.empty"), left + w / 2, top + h / 2 - 4, FAINT);
        }
        int hovered = cardAt(mouseX, mouseY);
        StumpGhost.show(pos, hovered >= 0 ? cards.get(hovered) : null);
        for (int slot = 0; slot < COLS * ROWS; slot++) {
            int i = scroll * COLS + slot;
            if (i >= cards.size()) break;
            RackPayloads.Card card = cards.get(i);
            int x = left + 7 + (slot % COLS) * CARD, y = top + 18 + (slot / COLS) * CARD;
            ResourceLocation cardSprite = i == hovered ? CARD_HOVER : card.ready() ? CARD_LIT : CARD_DIM;
            if (has(cardSprite)) g.blitSprite(cardSprite, x, y, CARD - 2, CARD - 2);
            else g.fill(x, y, x + CARD - 2, y + CARD - 2, i == hovered ? HOVER : card.ready() ? LIT : DIM);
            g.renderItem(card.result(), x + 2, y + 2);
            g.renderItemDecorations(font, card.result(), x + 2, y + 2);
            if (!card.ready()) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 300);
                g.fill(x, y, x + CARD - 2, y + CARD - 2, 0x99000000);
                g.pose().popPose();
            }
        }
        g.drawString(font, Component.translatable("exile_core.crafting.rack.hint"), left + 7, top + h - 14, FAINT, false);
        if (hovered >= 0) {
            RackPayloads.Card card = cards.get(hovered);
            List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, card.result()));
            lines.add(Component.translatable(card.ready() ? "exile_core.crafting.rack.ready" : "exile_core.crafting.rack.short")
                    .withStyle(card.ready() ? ChatFormatting.GOLD : ChatFormatting.GRAY));
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
    }

    private int cardAt(double mx, double my) {
        int col = (int) Math.floor((mx - left - 7) / CARD), row = (int) Math.floor((my - top - 18) / CARD);
        if (col < 0 || col >= COLS || row < 0 || row >= ROWS) return -1;
        int i = (scroll + row) * COLS + col;
        return i < cards.size() ? i : -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int i = cardAt(mouseX, mouseY);
        if (i < 0) return super.mouseClicked(mouseX, mouseY, button);
        PacketDistributor.sendToServer(new RackPayloads.Pick(pos, cards.get(i).recipe(), hasShiftDown(), cards.get(i).kind()));
        onClose();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int maxScroll = Math.max(0, (cards.size() + COLS - 1) / COLS - ROWS);
        scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, maxScroll);
        return true;
    }
}

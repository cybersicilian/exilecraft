package com.cybersicilian.exile_core.recipes.page;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.Things;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

/**
 * What the pack's recipe pages are written with: the Ledger's inks, and the real block textures things are worked on
 * (the stone you knap, the clay you form, the stump's top), so a page looks like the thing in the world rather than a
 * machine's menu. Every Exile mod's pages use it, so they read as one book.
 */
public final class Paper {
    private Paper() {}

    // The Ledger's paper and ink (ledger/client/LedgerScreen).
    public static final int PAPER = 0xFFEADCB8, PAPER_SHADE = 0xFFD9C79E, PAPER_EDGE = 0xFFC8B488;
    public static final int INK = 0xFF3A2A1A, FADED = 0xFF8C785A, RED_INK = 0xFF8A2A1A, GREEN_INK = 0xFF3E6A2A;
    public static final int BRASS = 0xFFB8913E, EMBER = 0xFFE07020, EMBER_DIM = 0x60301808;

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    public static TagKey<Item> itemTag(String id) { return TagKey.create(Registries.ITEM, ResourceLocation.parse(id)); }

    // ---- icons -------------------------------------------------------------------------------------------------

    /** The reader's own face: "by hand" means with your own hands. */
    public static final PageKind.Icon HAND_ICON = (g, x, y) -> {
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation skin = mc.player != null ? mc.player.getSkin().texture() : DefaultPlayerSkin.getDefaultTexture();
        PlayerFaceRenderer.draw(g, skin, x + 1, y + 1, 14);
    };

    /** A block's face, for worksites that have no item (the pit kiln, the charcoal pit). */
    public static PageKind.Icon blockIcon(Block block) { return (g, x, y) -> drawBlock(g, block, x, y, 16, 16); }

    // ---- things ------------------------------------------------------------------------------------------------

    /** An item, or a stand-in when the item is missing (a mod that is not installed). */
    public static Things stack(ResourceLocation id, Item fallback) { return Things.item(id, fallback); }

    public static Things stack(String id) { return stack(ResourceLocation.parse(id), Items.BARRIER); }

    public static Things key(String key, long amount) { return Things.key(key, amount); }

    public static Things anyOf(List<String> keys) { return Things.anyOf(keys); }

    public static Things blocks(TagKey<Block> tag) { return Things.blocks(tag); }

    // ---- drawing -----------------------------------------------------------------------------------------------

    /** Ink text, no shadow, as the Ledger writes. */
    public static void ink(PageSheet w, Component text, int x, int y, int colour) { w.addText(text, x, y, colour); }

    public static void ink(PageSheet w, Component text, int x, int y) { ink(w, text, x, y, INK); }

    /**
     * How tall text is when wrapped to a width (10 a line). Pages measure their words while they are built and size
     * themselves to fit, since a translation or a bigger number can always run longer than the English did.
     */
    public static int textHeight(Component text, int width) { return Minecraft.getInstance().font.split(text, width).size() * 10; }

    /** Wrapped ink text; returns the y below it. */
    public static int inkWrapped(PageSheet w, Component text, int x, int y, int width, int colour) {
        Font font = Minecraft.getInstance().font;
        for (FormattedCharSequence line : font.split(text, width)) {
            w.addText(line, x, y, colour);
            y += 10;
        }
        return y;
    }

    /** A block's texture tiled into a rectangle (its particle sprite: the side most players know it by). */
    public static void drawBlock(GuiGraphics g, Block block, int x, int y, int w, int h) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getBlockRenderer().getBlockModel(block.defaultBlockState()).getParticleIcon();
        g.blit(x, y, 0, w, h, sprite);
    }

    /** A block's top face tiled into a rectangle (a worktop seen from above), or its particle sprite if it has none. */
    public static void drawBlockTop(GuiGraphics g, Block block, int x, int y, int w, int h) {
        var state = block.defaultBlockState();
        var model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        var quads = model.getQuads(state, Direction.UP, RandomSource.create(42L));
        TextureAtlasSprite sprite = quads.isEmpty() ? model.getParticleIcon() : quads.get(0).getSprite();
        g.blit(x, y, 0, w, h, sprite);
    }

    /** A one-pixel frame. */
    public static void frame(GuiGraphics g, int x, int y, int w, int h, int colour) {
        g.fill(x, y, x + w, y + 1, colour);
        g.fill(x, y + h - 1, x + w, y + h, colour);
        g.fill(x, y, x + 1, y + h, colour);
        g.fill(x + w - 1, y, x + w, y + h, colour);
    }

    /** A thin ink rule. */
    public static void rule(GuiGraphics g, int x0, int y, int x1, int colour) { g.fill(x0, y, x1, y + 1, colour); }

    /** A heat gauge: {@code fraction} of a full bar, drawn as embers. */
    public static void heat(GuiGraphics g, int x, int y, int w, float fraction) {
        g.fill(x, y, x + w, y + 4, EMBER_DIM);
        g.fill(x, y, x + Math.round(w * Math.min(1f, fraction)), y + 4, EMBER);
    }

    // ---- words -------------------------------------------------------------------------------------------------

    public static Component tr(String key, Object... args) { return Component.translatable("exile_core.recipes." + key, args); }

    /** A duration in game ticks, as players think of it: seconds, minutes, or a share of a day. */
    public static Component time(int ticks) {
        int seconds = Math.max(1, Math.round(ticks / 20f));
        if (ticks >= 6000) {
            float days = ticks / 24000f;
            if (days >= 0.9f) return tr("time.days", String.format(Locale.ROOT, "%.1f", days).replace(".0", ""));
            if (days >= 0.4f) return tr("time.half_day");
            return tr("time.quarter_day");
        }
        if (seconds >= 90) return tr("time.minutes", Math.round(seconds / 60f));
        return tr("time.seconds", seconds);
    }
}

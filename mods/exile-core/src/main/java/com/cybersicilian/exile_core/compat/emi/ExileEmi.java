package com.cybersicilian.exile_core.compat.emi;

import com.cybersicilian.exile_core.ExileCore;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiRenderable;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;

/**
 * The pack's look inside EMI, shared by every Exile mod's recipe pages (one-mod rule: they read as one book). Every
 * page is a note on the Ledger's paper in its ink ({@code ledger/client/LedgerScreen}'s palette); surfaces are drawn
 * with the real block textures they are worked on (the stone you knap, the clay you form, the stump's top), so a page
 * looks like the thing in the world rather than a machine menu.
 */
public final class ExileEmi {
    private ExileEmi() {}

    // The Ledger's paper and ink.
    public static final int PAPER = 0xFFEADCB8, PAPER_SHADE = 0xFFD9C79E, PAPER_EDGE = 0xFFC8B488;
    public static final int INK = 0xFF3A2A1A, FADED = 0xFF8C785A, RED_INK = 0xFF8A2A1A, GREEN_INK = 0xFF3E6A2A;
    public static final int BRASS = 0xFFB8913E, EMBER = 0xFFE07020, EMBER_DIM = 0x60301808;

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    public static TagKey<Item> itemTag(String id) { return TagKey.create(Registries.ITEM, ResourceLocation.parse(id)); }

    /** A category named {@code emi.category.<ns>.<path>} in the lang file. */
    public static EmiRecipeCategory category(ResourceLocation id, EmiRenderable icon) {
        return new EmiRecipeCategory(id, icon, icon);
    }

    // ---- icons -------------------------------------------------------------------------------------------------

    /** The viewer's own face: "by hand" means with your own hands. */
    public static final EmiRenderable HAND_ICON = (g, x, y, delta) -> {
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation skin = mc.player != null ? mc.player.getSkin().texture()
                : DefaultPlayerSkin.getDefaultTexture();
        PlayerFaceRenderer.draw(g, skin, x + 1, y + 1, 14);
    };

    /** A block's face, for worksites that have no item (the pit kiln, the charcoal pit). */
    public static EmiRenderable blockIcon(Block block) {
        return (g, x, y, delta) -> drawBlock(g, block, x, y, 16, 16);
    }

    /** An item, or a stand-in when the item is missing (a mod that is not installed). */
    public static EmiStack stack(ResourceLocation id, ItemLike fallback) {
        return BuiltInRegistries.ITEM.getOptional(id).map(EmiStack::of).orElse(EmiStack.of(fallback));
    }

    public static EmiStack stack(String id) { return stack(ResourceLocation.parse(id), Items.BARRIER); }

    /** An item id or {@code #tag}, as the tables write them; empty when the item is missing. */
    public static EmiIngredient key(String key, long amount) {
        try {
            if (key.startsWith("#")) return EmiIngredient.of(itemTag(key.substring(1)), amount);
            ResourceLocation id = ResourceLocation.parse(key);
            return BuiltInRegistries.ITEM.getOptional(id).map(i -> (EmiIngredient) EmiStack.of(i, amount)).orElse(EmiStack.EMPTY);
        } catch (RuntimeException e) {
            return EmiStack.EMPTY;
        }
    }

    /** Any of a list of ids and tags (an alchemy ingredient's items). */
    public static EmiIngredient anyOf(List<String> keys) {
        List<EmiIngredient> parts = new ArrayList<>();
        for (String k : keys) {
            EmiIngredient i = key(k, 1);
            if (!i.isEmpty()) parts.add(i);
        }
        return parts.isEmpty() ? EmiStack.EMPTY : parts.size() == 1 ? parts.get(0) : EmiIngredient.of(parts);
    }

    /** The items of the blocks in a block tag (a kitchen appliance kind, the charcoal pit's logs). */
    public static EmiIngredient blocks(TagKey<Block> tag) {
        List<EmiIngredient> out = new ArrayList<>();
        BuiltInRegistries.BLOCK.getTag(tag).ifPresent(set -> set.forEach(h -> {
            Item item = h.value().asItem();
            if (item != Items.AIR) out.add(EmiStack.of(item));
        }));
        return out.isEmpty() ? EmiStack.EMPTY : EmiIngredient.of(out);
    }

    // ---- drawing -----------------------------------------------------------------------------------------------

    /** The page: paper with a darker deckle edge. Add it first, so everything else sits on it. */
    public static void paper(WidgetHolder w) {
        int width = w.getWidth(), height = w.getHeight();
        w.addDrawable(0, 0, width, height, (g, mx, my, d) -> {
            g.fill(0, 0, width, height, PAPER_EDGE);
            g.fill(1, 1, width - 1, height - 1, PAPER);
            g.fill(1, height - 2, width - 1, height - 1, PAPER_SHADE);
        });
    }

    /** Ink text, no shadow, as the Ledger writes. */
    public static void ink(WidgetHolder w, Component text, int x, int y, int colour) {
        w.addText(text, x, y, colour, false);
    }

    public static void ink(WidgetHolder w, Component text, int x, int y) { ink(w, text, x, y, INK); }

    /**
     * How tall text is when wrapped to a width (10 a line). Pages measure their words while they are built and size
     * themselves to fit, since a translation or a bigger number can always run longer than the English did.
     */
    public static int textHeight(Component text, int width) {
        return Minecraft.getInstance().font.split(text, width).size() * 10;
    }

    /** Wrapped ink text; returns the y below it. */
    public static int inkWrapped(WidgetHolder w, Component text, int x, int y, int width, int colour) {
        Font font = Minecraft.getInstance().font;
        for (FormattedCharSequence line : font.split(text, width)) {
            w.addText(line, x, y, colour, false);
            y += 10;
        }
        return y;
    }

    /** A block's texture tiled into a rectangle (its particle sprite: the side most players know it by). */
    public static void drawBlock(GuiGraphics g, Block block, int x, int y, int w, int h) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getBlockRenderer()
                .getBlockModel(block.defaultBlockState()).getParticleIcon();
        g.blit(x, y, 0, w, h, sprite);
    }

    /** A block's top face tiled into a rectangle (a worktop seen from above), or its particle sprite if it has none. */
    public static void drawBlockTop(GuiGraphics g, Block block, int x, int y, int w, int h) {
        var state = block.defaultBlockState();
        var model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        var quads = model.getQuads(state, net.minecraft.core.Direction.UP, net.minecraft.util.RandomSource.create(42L));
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

    /** A heat gauge: {@code need} of a full bar, drawn as embers. */
    public static void heat(GuiGraphics g, int x, int y, int w, float fraction) {
        g.fill(x, y, x + w, y + 4, EMBER_DIM);
        g.fill(x, y, x + Math.round(w * Math.min(1f, fraction)), y + 4, EMBER);
    }

    // ---- words -------------------------------------------------------------------------------------------------

    public static Component tr(String key, Object... args) { return Component.translatable("exile_core.emi." + key, args); }

    /** A duration in game ticks, as players think of it: seconds, minutes, or a share of a day. */
    public static Component time(int ticks) {
        int seconds = Math.max(1, Math.round(ticks / 20f));
        if (ticks >= 6000) {
            float days = ticks / 24000f;
            if (days >= 0.9f) return tr("time.days", String.format(java.util.Locale.ROOT, "%.1f", days).replace(".0", ""));
            if (days >= 0.4f) return tr("time.half_day");
            return tr("time.quarter_day");
        }
        if (seconds >= 90) return tr("time.minutes", Math.round(seconds / 60f));
        return tr("time.seconds", seconds);
    }

    /** A base recipe whose page is paper: subclasses draw on it in {@link #draw}. */
    public abstract static class Page extends BasicEmiRecipe {
        protected Page(EmiRecipeCategory category, ResourceLocation id, int width, int height) {
            super(category, id, width, height);
        }

        @Override
        public final void addWidgets(WidgetHolder w) {
            paper(w);
            draw(w);
        }

        protected abstract void draw(WidgetHolder w);
    }
}

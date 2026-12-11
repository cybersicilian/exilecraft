package com.cybersicilian.exile_core.ui.client;

import com.mojang.datafixers.util.Either;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;

/**
 * A tooltip line of icons and figures (docs/feedback.md, Icons before words): pieces left to right, each centred on the
 * line. A tooltip keeps writing its line as words, so searches still find them; {@link #swap} then draws the icons in
 * the words' place (from {@code RenderTooltipEvent.GatherComponents}), and holding Alt shows the words again.
 */
public record IconLine(List<Piece> pieces) implements TooltipComponent {
    /** One icon, run of text or gap. */
    public interface Piece {
        int width(Font font);

        int height();

        void draw(GuiGraphics g, Font font, int x, int y);

        static Piece text(String text, int color) { return new Text(text, color); }

        static Piece text(Component text, int color) { return new Text(text.getString(), color); }

        static Piece gap(int px) { return new Gap(px); }

        /** An item at half size (8), so 16-pixel art stays crisp. */
        static Piece small(ItemStack stack) { return new Item(stack, 8); }

        /** An item at its own size (16). */
        static Piece item(ItemStack stack) { return new Item(stack, 16); }

        /** A GUI sprite ({@code textures/gui/sprites}) at its own size. */
        static Piece sprite(ResourceLocation id, int width, int height) { return new Sprite(id, width, height); }

        /** 16-pixel textures on the block atlas, drawn one over another, such as a Tinkers modifier icon. */
        static Piece atlas(List<ResourceLocation> layers) { return new Atlas(layers); }

        /** An icon with its figure over its lower right corner, as a stack's count is; none at 1 or less. */
        static Piece counted(Piece icon, int count) { return count > 1 ? new Counted(icon, count) : icon; }

        /** A periodic-table chip: {@code text} on a tile of {@code rgb}, in black or white, whichever reads. */
        static Piece chip(String text, int rgb) { return new Chip(text, rgb & 0xFFFFFF); }

        /** A pip meter: {@code filled} of {@code total} pips lit in {@code argb}, the rest dim (a gauge in place of a word). */
        static Piece meter(int filled, int total, int argb) { return new Meter(filled, total, argb); }

        /** The dim "Alt" that ends a line whose icons a player may want named. */
        static Piece hint() { return text("Alt", HINT); }
    }

    private static final int TEXT_H = 8, LINE_GAP = 2, PIECE_GAP = 1, HINT = 0xFF555555;

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterClientTooltipComponentFactoriesEvent e) -> e.register(IconLine.class, Client::new));
    }

    /** For screenshots ({@code -Dexile.words=true}): as if the key were held. */
    private static final boolean ALWAYS_WORDS = Boolean.getBoolean("exile.words");

    /** Whether the player holds the key that shows words for icons, and keeps a card still ({@code dusk/CardStack}). */
    public static boolean words() { return ALWAYS_WORDS || Screen.hasAltDown(); }

    /** Draws {@code pieces} in place of the line {@code words}, if the tooltip holds it and Alt is up. */
    public static boolean swap(List<Either<FormattedText, TooltipComponent>> tooltip, Component words, List<Piece> pieces) {
        if (words() || pieces.isEmpty()) return false;
        int at = find(tooltip, words);
        if (at < 0) return false;
        tooltip.set(at, Either.right(new IconLine(List.copyOf(pieces))));
        return true;
    }

    /** Where the line {@code words} is in the tooltip, or -1. */
    public static int find(List<Either<FormattedText, TooltipComponent>> tooltip, Component words) {
        for (int i = 0; i < tooltip.size(); i++) {
            if (tooltip.get(i).left().filter(words::equals).isPresent()) return i;
        }
        return -1;
    }

    public static int width(Font font, List<Piece> pieces) {
        int w = -PIECE_GAP;
        for (Piece p : pieces) w += p.width(font) + PIECE_GAP;
        return Math.max(0, w);
    }

    public static int height(List<Piece> pieces) {
        int h = TEXT_H;
        for (Piece p : pieces) h = Math.max(h, p.height());
        return h;
    }

    /** Draws pieces left to right from (x, y), each centred on the tallest. */
    public static void draw(GuiGraphics g, Font font, List<Piece> pieces, int x, int y) {
        int h = height(pieces);
        for (Piece p : pieces) {
            p.draw(g, font, x, y + (h - p.height()) / 2);
            x += p.width(font) + PIECE_GAP;
        }
    }

    private record Text(String text, int color) implements Piece {
        @Override
        public int width(Font font) { return font.width(text); }

        @Override
        public int height() { return TEXT_H; }

        @Override
        public void draw(GuiGraphics g, Font font, int x, int y) { g.drawString(font, text, x, y, color, true); }
    }

    private record Chip(String text, int rgb) implements Piece {
        @Override
        public int width(Font font) { return font.width(text) + 3; }

        @Override
        public int height() { return TEXT_H + 1; }

        @Override
        public void draw(GuiGraphics g, Font font, int x, int y) {
            g.fill(x, y, x + width(font), y + height(), 0xFF000000 | rgb);
            int r = rgb >> 16 & 0xFF, gr = rgb >> 8 & 0xFF, b = rgb & 0xFF;
            boolean light = (r * 299 + gr * 587 + b * 114) / 1000 >= 140;
            g.drawString(font, text, x + 2, y + 1, light ? 0xFF101010 : 0xFFFFFFFF, false);
        }
    }

    private record Meter(int filled, int total, int argb) implements Piece {
        private static final int PIP_W = 3, PIP_H = 6, DIM = 0xFF3A3A3A;

        @Override
        public int width(Font font) { return total * (PIP_W + 1) - 1; }

        @Override
        public int height() { return PIP_H; }

        @Override
        public void draw(GuiGraphics g, Font font, int x, int y) {
            for (int i = 0; i < total; i++) {
                int px = x + i * (PIP_W + 1);
                g.fill(px, y, px + PIP_W, y + PIP_H, i < filled ? argb : DIM);
            }
        }
    }

    private record Gap(int px) implements Piece {
        @Override
        public int width(Font font) { return px; }

        @Override
        public int height() { return 0; }

        @Override
        public void draw(GuiGraphics g, Font font, int x, int y) {}
    }

    private record Item(ItemStack stack, int size) implements Piece {
        @Override
        public int width(Font font) { return size; }

        @Override
        public int height() { return size; }

        @Override
        public void draw(GuiGraphics g, Font font, int x, int y) {
            float scale = size / 16F;
            g.pose().pushPose();
            g.pose().translate(x, scale < 1 ? y - 0.5F : y, 0);
            g.pose().scale(scale, scale, 1F);
            g.renderFakeItem(stack, 0, 0);
            g.pose().popPose();
        }
    }

    private record Sprite(ResourceLocation id, int w, int h) implements Piece {
        @Override
        public int width(Font font) { return w; }

        @Override
        public int height() { return h; }

        @Override
        public void draw(GuiGraphics g, Font font, int x, int y) { g.blitSprite(id, x, y, w, h); }
    }

    private record Atlas(List<ResourceLocation> layers) implements Piece {
        @Override
        public int width(Font font) { return 16; }

        @Override
        public int height() { return 16; }

        @Override
        public void draw(GuiGraphics g, Font font, int x, int y) {
            var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
            for (ResourceLocation id : layers) g.blit(x, y, 0, 16, 16, atlas.apply(id));
        }
    }

    private record Counted(Piece icon, int count) implements Piece {
        @Override
        public int width(Font font) { return icon.width(font); }

        @Override
        public int height() { return icon.height(); }

        @Override
        public void draw(GuiGraphics g, Font font, int x, int y) {
            icon.draw(g, font, x, y);
            String figure = String.valueOf(count);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.drawString(font, figure, x + width(font) + 1 - font.width(figure), y + height() - 7, 0xFFFFFFFF, true);
            g.pose().popPose();
        }
    }

    private record Client(IconLine line) implements ClientTooltipComponent {
        @Override
        public int getHeight() { return IconLine.height(line.pieces) + LINE_GAP; }

        @Override
        public int getWidth(Font font) { return IconLine.width(font, line.pieces); }

        @Override
        public void renderImage(Font font, int x, int y, GuiGraphics g) { IconLine.draw(g, font, line.pieces, x, y); }
    }
}

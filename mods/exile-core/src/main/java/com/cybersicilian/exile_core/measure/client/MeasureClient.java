package com.cybersicilian.exile_core.measure.client;

import com.cybersicilian.exile.rules.sense.Figures;
import com.cybersicilian.exile_core.measure.BucketKinds;
import com.cybersicilian.exile_core.measure.Measure;
import com.cybersicilian.exile_core.skills.Senses;
import com.cybersicilian.exile_core.ui.client.IconLine;
import com.cybersicilian.exile_core.ui.client.IconLine.Piece;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * How a part-full bucket shows its measure ({@link Measure}): a bar in the fluid's colour where a tool's wear bar
 * sits, and on the tooltip a little gauge with the figure in mB (docs/feedback.md, Icons before words), read at your
 * Precision as a card's figures are (#2142: the gauge's figure is a drawn piece, which the card's rounding does not
 * reach); Alt gives the words. A whole bucket shows neither: it looks as it always has.
 */
public final class MeasureClient {
    private static final int GRAY = 0xFFAAAAAA;
    /** The fluid's colour for the bar and gauge, read once per fluid from its still texture and tint. */
    private static final Map<Fluid, Integer> COLOURS = new ConcurrentHashMap<>();

    private MeasureClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(MeasureClient::decorators);
        NeoForge.EVENT_BUS.addListener(MeasureClient::tooltip);
        NeoForge.EVENT_BUS.addListener(MeasureClient::icons);
    }

    private static void decorators(RegisterItemDecorationsEvent e) {
        for (Item item : BucketKinds.items()) e.register(item, MeasureClient::bar);
    }

    /** The fill bar: 13 pixels for the brim, under the item, as vanilla's wear bar is drawn. */
    private static boolean bar(GuiGraphics g, Font font, ItemStack stack, int x, int y) {
        if (!Measure.part(stack)) return false;
        FluidStack in = Measure.contents(stack);
        if (in.isEmpty()) return false;
        int w = Math.max(1, Math.round(13f * in.getAmount() / Measure.FULL));
        g.fill(RenderType.guiOverlay(), x + 2, y + 13, x + 15, y + 15, 200, 0xFF000000);
        g.fill(RenderType.guiOverlay(), x + 2, y + 13, x + 2 + w, y + 14, 200, colour(in));
        return false;
    }

    private static void tooltip(ItemTooltipEvent e) {
        FluidStack in = measured(e.getItemStack());
        if (!in.isEmpty()) e.getToolTip().add(words(in));
    }

    private static void icons(RenderTooltipEvent.GatherComponents e) {
        FluidStack in = measured(e.getItemStack());
        if (in.isEmpty()) return;
        IconLine.swap(e.getTooltipElements(), words(in), List.of(
                new Gauge(colour(in), in.getAmount() / (float) Measure.FULL), Piece.gap(2),
                Piece.text(Figures.read(in.getAmount(), 0, false, Senses.precision()) + " mB", GRAY)));
    }

    /** A part-full bucket's contents; empty for anything else. */
    private static FluidStack measured(ItemStack stack) {
        return Measure.part(stack) ? Measure.contents(stack) : FluidStack.EMPTY;
    }

    private static Component words(FluidStack in) {
        return Component.translatable("tooltip.exile_core.measure", in.getAmount(), Measure.FULL).withStyle(ChatFormatting.GRAY);
    }

    /** The fluid's colour: the middle of its still texture times its tint (water's grey texture tinted blue). */
    private static int colour(FluidStack in) {
        return COLOURS.computeIfAbsent(in.getFluid(), f -> {
            IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(f);
            int tint = ext.getTintColor(in);
            TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ext.getStillTexture(in));
            int abgr = sprite.getPixelRGBA(0, sprite.contents().width() / 2, sprite.contents().height() / 2);
            int r = (abgr & 0xFF) * ((tint >> 16) & 0xFF) / 255;
            int gr = ((abgr >> 8) & 0xFF) * ((tint >> 8) & 0xFF) / 255;
            int b = ((abgr >> 16) & 0xFF) * (tint & 0xFF) / 255;
            return 0xFF000000 | r << 16 | gr << 8 | b;
        });
    }

    /** A little upright gauge, 6 by 10, filled to the share in the fluid's colour. */
    private record Gauge(int colour, float share) implements Piece {
        @Override
        public int width(Font font) { return 6; }

        @Override
        public int height() { return 10; }

        @Override
        public void draw(GuiGraphics g, Font font, int x, int y) {
            g.fill(x, y, x + 6, y + 10, 0xFF6B5A44);
            g.fill(x + 1, y + 1, x + 5, y + 9, 0xFF1E1A16);
            int h = Math.max(1, Math.round(8 * share));
            g.fill(x + 1, y + 9 - h, x + 5, y + 9, colour);
        }
    }
}

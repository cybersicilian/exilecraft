package com.cybersicilian.exile_core.house.client;

import com.cybersicilian.exile.rules.FurnitureSpec;
import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.RoomScore;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.FurnitureTable;
import com.cybersicilian.exile_core.ui.client.IconLine;
import com.cybersicilian.exile_core.ui.client.IconLine.Piece;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * What a piece of furniture gives a room, on its tooltip: the quality or aesthetics icon and the furniture table's
 * value (docs/houses.md); Alt gives the words, with its kind. The table reaches a remote client through
 * {@link com.cybersicilian.exile_core.viewer.ViewerTables}.
 */
public final class FurnitureTooltip {
    private static final int GRAY = 0xFFAAAAAA;

    private FurnitureTooltip() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(FurnitureTooltip::tooltip);
        NeoForge.EVENT_BUS.addListener(FurnitureTooltip::icons);
    }

    private static void tooltip(ItemTooltipEvent e) {
        for (FurnitureSpec spec : specs(e.getItemStack())) e.getToolTip().add(words(spec));
    }

    private static void icons(RenderTooltipEvent.GatherComponents e) {
        for (FurnitureSpec spec : specs(e.getItemStack())) {
            IconLine.swap(e.getTooltipElements(), words(spec), List.of(
                    Piece.sprite(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "ledger/stat/" + stat(spec)), 8, 8),
                    Piece.gap(1), Piece.text(value(spec), GRAY)));
        }
    }

    /**
     * The rows a room would score this item by once placed or hung: the row of the state it is placed in, then the
     * best row a state of the block can reach when that scores higher (a carved memorial, a case holding a storied
     * item; #2935). None for litter, which only takes away.
     */
    private static List<FurnitureSpec> specs(ItemStack stack) {
        if (stack.isEmpty()) return List.of();
        List<FurnitureSpec> out = new ArrayList<>(2);
        FurnitureSpec best = null;
        FurnitureSpec spec = null;
        if (stack.getItem() instanceof BlockItem b) {
            spec = FurnitureTable.INSTANCE.forBlock(b.getBlock().defaultBlockState());
            best = FurnitureTable.INSTANCE.bestState(b.getBlock());
        }
        if (spec == null) spec = FurnitureTable.INSTANCE.forKey(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (scores(spec)) out.add(spec);
        if (scores(best) && (spec == null || best.value() > spec.value())) out.add(best);
        return out;
    }

    private static boolean scores(FurnitureSpec spec) {
        return spec != null && !spec.category().equals(HomeScore.GARBAGE_CATEGORY);
    }

    private static String stat(FurnitureSpec spec) { return RoomScore.AESTHETIC.contains(spec.category()) ? "aesthetics" : "quality"; }

    private static String value(FurnitureSpec spec) {
        double v = spec.value();
        return v == Math.rint(v) ? Integer.toString((int) v) : String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "");
    }

    private static Component words(FurnitureSpec spec) {
        return Component.translatable("tooltip.exile_core.furnishing." + stat(spec), value(spec),
                Component.translatableWithFallback("exile_core.furnishing." + spec.category(), spec.category()))
                .withStyle(ChatFormatting.GRAY);
    }
}

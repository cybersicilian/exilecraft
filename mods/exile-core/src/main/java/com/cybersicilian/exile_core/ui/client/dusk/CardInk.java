package com.cybersicilian.exile_core.ui.client.dusk;

import com.mojang.datafixers.util.Either;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The colours words are written in on a card: vanilla's sixteen in their muted dusk shades, and an item's name in its
 * rank's. A colour of a mod's own choosing is left as it is.
 */
public final class CardInk {
    private static final Map<Integer, Integer> SHADES = Map.ofEntries(
            Map.entry(0x0000AA, 0x5C7CC4), Map.entry(0x00AA00, Dusk.UNCOMMON), Map.entry(0x00AAAA, 0x67A6A6),
            Map.entry(0xAA0000, 0xC2493C), Map.entry(0xAA00AA, 0x9C74CC), Map.entry(0xFFAA00, Dusk.LEGENDARY),
            Map.entry(0xAAAAAA, 0xB4A78C), Map.entry(0x555555, Dusk.MUTED), Map.entry(0x5555FF, Dusk.RARE),
            Map.entry(0x55FF55, Dusk.UNCOMMON), Map.entry(0x55FFFF, 0x86C4D8), Map.entry(0xFF5555, 0xDC7462),
            Map.entry(0xFF55FF, Dusk.EPIC), Map.entry(0xFFFF55, Dusk.GILT_HI));

    private CardInk() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CardInk::write);
    }

    private static void write(RenderTooltipEvent.GatherComponents e) {
        List<Either<FormattedText, TooltipComponent>> lines = e.getTooltipElements();
        boolean item = !e.getItemStack().isEmpty();
        int rank = ItemRank.of(e.getItemStack());
        int heading = rank == 0 ? Dusk.HEADING : ItemRank.colour(rank);
        for (int i = 0; i < lines.size(); i++) {
            int name = i == 0 && item ? heading : -1;
            lines.set(i, lines.get(i).mapLeft(text -> inked(text, name, item)));
        }
    }

    /** The text in dusk's shades; {@code name} colours what vanilla's colours coloured, unless it is -1. */
    static FormattedText inked(FormattedText text, int name, boolean item) {
        MutableComponent out = Component.empty();
        text.visit((style, words) -> {
            out.append(Component.literal(words).withStyle(style.withColor(colour(style.getColor(), name, item))));
            return Optional.<Object>empty();
        }, Style.EMPTY);
        return out;
    }

    private static TextColor colour(TextColor c, int name, boolean item) {
        if (item && (c == null || c.getValue() == 0xFFFFFF)) return TextColor.fromRgb(name >= 0 ? name : Dusk.TEXT);
        Integer shade = c == null ? null : SHADES.get(c.getValue());
        return shade == null ? c : TextColor.fromRgb(name >= 0 ? name : shade);
    }
}

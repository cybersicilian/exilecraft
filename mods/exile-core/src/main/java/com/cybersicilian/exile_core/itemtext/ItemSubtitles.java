package com.cybersicilian.exile_core.itemtext;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * The line right under an item's name that says what it is in a science's own notation: a chemical's formula
 * ("KNO₃"), an ore's mineral ("Hematite Fe₂O₃"), a plant's or creature's scientific name ("Quercus robur"). Each
 * science registers one source; a source answers {@code null} for items it has nothing to say about.
 *
 * <p>It runs late ({@link EventPriority#LOW}) so the subtitle lands directly under the name, above the "formerly" and
 * "does" lines {@link ItemTextClient} adds and above every mod's own lines. Sources are asked in registration order.
 */
public final class ItemSubtitles {
    private static final List<Function<ItemStack, Component>> SOURCES = new CopyOnWriteArrayList<>();

    private ItemSubtitles() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, ItemTooltipEvent.class, ItemSubtitles::onTooltip);
    }

    /** Adds a source: the stack in, its subtitle line out, or {@code null} for none. */
    public static void register(Function<ItemStack, Component> source) {
        SOURCES.add(source);
    }

    static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        List<Component> lines = event.getToolTip();
        if (stack.isEmpty() || lines.isEmpty()) return;
        int at = 1;
        for (Function<ItemStack, Component> source : SOURCES) {
            Component line = source.apply(stack);
            if (line != null) lines.add(at++, line);
        }
    }
}

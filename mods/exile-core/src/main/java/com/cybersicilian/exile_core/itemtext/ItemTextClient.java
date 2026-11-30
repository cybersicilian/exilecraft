package com.cybersicilian.exile_core.itemtext;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Item text from language files, for any item, ours or a third party's (style guide: Naming and Item text). A pack
 * renames an item by overriding its own lang key; these optional keys add the rest of the tooltip:
 * <ul>
 *   <li>{@code item_text.<ns>.<path>.formerly}: the item's old name, on the second line, so wikis still help;</li>
 *   <li>{@code item_text.<ns>.<path>.does}: what it does, one line of plain words;</li>
 *   <li>{@code item_text.<ns>.<path>.lore}: one line of lore, grey italics, last.</li>
 * </ul>
 * Data only: a resource pack or any mod's {@code assets/<ns>/lang/en_us.json} can add them. Nothing is shown for a key
 * that is missing.
 */
public final class ItemTextClient {
    private ItemTextClient() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, ItemTextClient::onTooltip);
    }

    static void onTooltip(ItemTooltipEvent event) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        String base = "item_text." + id.getNamespace() + "." + id.getPath() + ".";
        List<Component> lines = event.getToolTip();
        if (lines.isEmpty()) return;
        int at = 1;
        if (I18n.exists(base + "formerly")) {
            lines.add(at++, Component.translatable("exile_core.item_text.formerly",
                    Component.translatable(base + "formerly")).withStyle(ChatFormatting.DARK_GRAY));
        }
        if (I18n.exists(base + "does")) {
            lines.add(Math.min(at, lines.size()), Component.translatable(base + "does").withStyle(ChatFormatting.GRAY));
        }
        if (I18n.exists(base + "lore")) {
            lines.add(Component.translatable(base + "lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }
}

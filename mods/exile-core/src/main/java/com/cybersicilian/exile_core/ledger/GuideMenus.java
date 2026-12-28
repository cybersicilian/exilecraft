package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;

/**
 * Only these read-only book items open their menus on the server. The Aether menu has real inventory
 * slots and Wilder Nature sends its field data with the menu. Never trust a client-supplied item or class.
 * The pinned readers use the hand only for the discarded return stack. No swaps or item-use events.
 */
public enum GuideMenus {
    AETHER("aether:book_of_lore", "com.aetherteam.aether.item.miscellaneous.LoreBookItem"),
    FIELD("wildernature:field_guide", "net.satisfy.wildernature.core.item.FieldGuideItem"),
    VOLTAIC("voltaic:guidebook", "voltaic.common.item.gear.ItemGuidebook");

    public final ResourceLocation id;
    private final String reader;

    GuideMenus(String id, String reader) {
        this.id = ResourceLocation.parse(id);
        this.reader = reader;
    }

    static void open(ServerPlayer player, String key) {
        if (!player.isAlive() || player.isSpectator() || player.containerMenu != player.inventoryMenu) return;
        for (GuideMenus guide : values()) {
            if (!guide.id.toString().equals(key)) continue;
            var item = BuiltInRegistries.ITEM.get(guide.id);
            if (guide.reader.equals(item.getClass().getName()) && !player.isShiftKeyDown()) {
                try {
                    item.use(player.level(), player, InteractionHand.MAIN_HAND);
                    if (player.containerMenu != player.inventoryMenu) return;
                } catch (RuntimeException | LinkageError ex) {
                    ExileCore.LOGGER.warn("Could not open guide {}", guide.id, ex);
                }
            }
            player.displayClientMessage(Component.translatable("exile_core.ledger.guides.failed"), false);
            return;
        }
    }
}

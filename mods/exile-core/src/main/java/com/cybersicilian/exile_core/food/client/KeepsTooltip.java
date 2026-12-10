package com.cybersicilian.exile_core.food.client;

import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.StoredRoom;
import com.cybersicilian.exile_core.ui.client.IconLine;
import com.cybersicilian.exile_core.ui.client.IconLine.Piece;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Where a stamped food in an open container keeps (#2923, from #84): the room's storage class, which ages it
 * ({@link com.cybersicilian.exile_core.food.StoredFood}), as an icon and its rate, icon first (docs/feedback.md, Icons
 * before words): a snowflake for a cold room or icebox, Cellar Sense's cask for a cellar, a sun for a warm room, a
 * flame for a hot one, with the speed it spoils at ("\u00d70.5", the room card's figure). Holding Alt gives the words. The server says the room
 * when the container opens ({@link StoredRoom}); food in the player's own inventory shows nothing.
 */
public final class KeepsTooltip {
    private static final ResourceLocation COLD = sprite("ledger/harm/cold"), CELLAR = sprite("perk/fermentation/cellar_sense"),
            HOT = sprite("ledger/harm/fire");
    private static final int ICON = 8, GRAY = 0xFFAAAAAA;

    private KeepsTooltip() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(KeepsTooltip::tooltip);
        NeoForge.EVENT_BUS.addListener(KeepsTooltip::icons);
    }

    private static void tooltip(ItemTooltipEvent e) {
        Spoilage.Storage keeps = keeps(e.getItemStack());
        if (keeps != null) e.getToolTip().add(words(keeps));
    }

    private static void icons(RenderTooltipEvent.GatherComponents e) {
        Spoilage.Storage keeps = keeps(e.getItemStack());
        if (keeps != null) IconLine.swap(e.getTooltipElements(), words(keeps), List.of(icon(keeps), Piece.gap(1),
                Piece.text(Component.translatable(key("keeps_figure", keeps)).getString(), GRAY)));
    }

    /** Where {@code stack} keeps: a stamped food under the mouse in a container's own slot, as the server said. */
    private static @Nullable Spoilage.Storage keeps(ItemStack stack) {
        if (stack.isEmpty() || !stack.has(ExileFood.STAMP.get())
                || !(Minecraft.getInstance().screen instanceof AbstractContainerScreen<?> screen)) return null;
        Slot slot = screen.getSlotUnderMouse();
        if (slot == null || slot.container instanceof Inventory
                || !ItemStack.isSameItemSameComponents(slot.getItem(), stack)) return null;
        Spoilage.Storage keeps = StoredRoom.keeps(screen.getMenu().containerId);
        return keeps == Spoilage.Storage.SEALED ? null : keeps;   // a room is never sealed; a jar is (its own line)
    }

    private static Piece icon(Spoilage.Storage keeps) {
        return switch (keeps) {
            case COLD_ROOM, ICEBOX -> Piece.sprite(COLD, ICON, ICON);
            case CELLAR -> Piece.sprite(CELLAR, ICON, ICON);
            case HOT -> Piece.sprite(HOT, ICON, ICON);
            case WARM, SEALED -> Piece.small(new ItemStack(Items.SUNFLOWER));
        };
    }

    /** The room card's words for the room's keeping (house/CoreRoomFacts), so the card and the food agree. */
    private static Component words(Spoilage.Storage keeps) {
        return Component.translatable(key("keeps", keeps)).withStyle(ChatFormatting.GRAY);
    }

    /** A room card key: {@code exile_core.room_card.keeps.cellar}, {@code ...keeps_figure.cellar}. */
    private static String key(String part, Spoilage.Storage keeps) {
        return "exile_core.room_card." + part + "." + keeps.name().toLowerCase(Locale.ROOT);
    }

    private static ResourceLocation sprite(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path);
    }
}

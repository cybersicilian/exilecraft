package com.cybersicilian.exile_core.vanity.dye;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A dye carried on the thing itself (#1538): the paraglider and Accessories pieces drawn on the body have no row of
 * their own, so they hold their dye in the {@code exile_core:carried_dye} component. Right-click a dye (plain or a
 * wearable vial) onto such a piece in the inventory to put it on; right-click the piece with an empty cursor to take it
 * back, as a bundle gives up its items. One dye a piece; a new one swaps the old out. Never used up. The item renderer
 * draws a piece in its dye wherever it shows ({@code mixin/vanity/ItemDyeMixin}). Which pieces take a dye is the item
 * tag {@code exile_core:takes_dye}.
 */
public final class CarriedDye {
    private CarriedDye() {}

    public static final TagKey<Item> TAKES_DYE = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "takes_dye"));

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    /** The dye a piece carries, as a one-item container (it compares by content, so menus don't resend it). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> DYE =
            COMPONENTS.registerComponentType("carried_dye", b -> b.persistent(ItemContainerContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC));

    static void init(IEventBus modBus) {
        COMPONENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(CarriedDye::onStacked);
        NeoForge.EVENT_BUS.addListener(CarriedDye::onTooltip);
    }

    /** The dye {@code piece} carries, or empty. */
    public static ItemStack of(ItemStack piece) {
        ItemContainerContents c = piece.get(DYE.get());
        if (c == null) return ItemStack.EMPTY;
        for (ItemStack s : c.nonEmptyItemsCopy()) return s;
        return ItemStack.EMPTY;
    }

    /** Puts {@code dye} (one) on {@code piece}, or takes its dye off when {@code dye} is empty. */
    public static void set(ItemStack piece, ItemStack dye) {
        if (dye.isEmpty()) piece.remove(DYE.get());
        else piece.set(DYE.get(), ItemContainerContents.fromItems(List.of(dye.copyWithCount(1))));
    }

    /** Right-click in the inventory: a dye onto a piece puts it on (swapping), an empty cursor takes it off. */
    private static void onStacked(ItemStackedOnOtherEvent e) {
        Player p = e.getPlayer();
        ItemStack piece = e.getStackedOnItem(), carried = e.getCarriedItem();
        if (e.getClickAction() != ClickAction.SECONDARY || piece.getCount() != 1 || !piece.is(TAKES_DYE)
                || !e.getSlot().allowModification(p)) return;
        ItemStack old = of(piece);
        if (carried.isEmpty()) {
            if (old.isEmpty()) return;
            e.setCanceled(true);
            set(piece, ItemStack.EMPTY);
            e.getCarriedSlotAccess().set(old);
        } else {
            if (!Dyes.fits(carried)) return;
            e.setCanceled(true);
            set(piece, carried);
            carried.shrink(1);
            if (!old.isEmpty()) {
                if (carried.isEmpty()) e.getCarriedSlotAccess().set(old);
                else if (!p.level().isClientSide) p.getInventory().placeItemBackInInventory(old);
            }
        }
        e.getSlot().setChanged();
        if (!p.level().isClientSide) p.level().playSound(null, p.blockPosition(), SoundEvents.DYE_USE, SoundSource.PLAYERS, 0.7F, 1.1F);
    }

    /** A dyed piece names its dye under its name. */
    private static void onTooltip(ItemTooltipEvent e) {
        ItemStack dye = of(e.getItemStack());
        if (dye.isEmpty()) return;
        e.getToolTip().add(Math.min(1, e.getToolTip().size()), Component.translatableWithFallback("exile_core.dye.carried", "Dyed: %s",
                dye.getHoverName()).withStyle(ChatFormatting.GRAY));
    }
}

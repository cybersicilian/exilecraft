package com.cybersicilian.exile_core.compat.ie;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Any hammer forms Immersive Engineering's kept machines (coke oven, blast furnaces, excavator, sample drill). Ian,
 * 2026-12-05: "let's just make it any hammer, and then get rid of the engineer's hammer". Exile's own form step runs
 * first (it cancels the click when it forms or shows ghosts); this runs after it, at low priority, and hands the click
 * to IE's multiblocks. IE's classes are named only in {@link IeForming}, loaded only when IE is.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class AnyHammerForms {
    public static final TagKey<Item> FORMING_HAMMERS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "forming_hammers"));

    private AnyHammerForms() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || e.getLevel().isClientSide() || !e.getItemStack().is(FORMING_HAMMERS)) return;
        if (!ModList.get().isLoaded("immersiveengineering")) return;
        if (IeForming.tryForm(e.getLevel(), e.getPos(), e.getFace(), e.getEntity(), e.getItemStack())) {
            Beats.beat(e.getEntity(), WorkBeat.STRIKE, "smithy");
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }
}

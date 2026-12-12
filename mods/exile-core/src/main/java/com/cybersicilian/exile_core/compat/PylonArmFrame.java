package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The HV pylon's cross arm is a frame for Immersive Engineering's wire, not a Crafts &amp; Additions wire node (#3370,
 * split from #1399; Ian, 2026-12-01: the pylons carry IE's wire). Light Bulb Addon's arm still implements CA's wire
 * node in its own code, so a CA spool used on it would string a second overhead wire beside IE's. This refuses that
 * use, no mixin needed: the click is cancelled before the spool's own use, and the refusal shows IE's connectors as the
 * answer. IE's relays and connectors go on the arm's faces and IE's coils run between them, 128 blocks tower to tower.
 */
public final class PylonArmFrame {
    static final ResourceLocation ARM = ResourceLocation.fromNamespaceAndPath("light_bulb_addon_create_crafts_and__addions", "pylon_arm");
    private static final ResourceLocation MV = ResourceLocation.fromNamespaceAndPath("immersiveengineering", "connector_mv");
    private static final ResourceLocation HV = ResourceLocation.fromNamespaceAndPath("immersiveengineering", "connector_hv");

    private PylonArmFrame() {}

    static void init(IEventBus game) {
        game.addListener(PylonArmFrame::onUse);
    }

    /** Whether {@code stack} is one of Crafts &amp; Additions' wire spools, which string its overhead wire. */
    static boolean caSpool(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return "createaddition".equals(id.getNamespace()) && id.getPath().endsWith("_spool");
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!caSpool(e.getItemStack())) return;
        if (!ARM.equals(BuiltInRegistries.BLOCK.getKey(e.getLevel().getBlockState(e.getPos()).getBlock()))) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.FAIL);
        if (e.getEntity() instanceof ServerPlayer sp) Cue.no(sp, e.getPos(), Why.WRONG_TOOL, item(MV), item(HV));
    }

    private static ItemStack item(ResourceLocation id) {
        return BuiltInRegistries.ITEM.getOptional(id).filter(i -> i != Items.AIR).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }
}

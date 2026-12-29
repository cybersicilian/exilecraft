package com.cybersicilian.exile_core.crafting.client;

import com.cybersicilian.exile_core.crafting.CraftingEvents;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.RackPayloads;
import com.cybersicilian.exile_core.ui.client.BlockedSlot;
import com.cybersicilian.exile_core.ui.client.InventoryViews;
import com.cybersicilian.exile_core.ui.client.board.WorldBoards;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.TextureAtlasStitchedEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client side of crafting: the stump's grid renderer, your own grid's locked cells blocked out, and the card rack. */
public final class CraftingClient {
    private CraftingClient() {}

    public static void init(IEventBus modBus) {
        GridDrag.register();
        CairnDressing.register();
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item e) ->
                e.register((stack,tint) -> tint == 0 ? 0xFFDA243D : 0xFFFFFFFF, CraftingRegistry.BLOOD_VESSEL.get()));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e) -> {
            var type=e.getItemStack().get(CraftingRegistry.BOUND_SOUL.get());
            if (type!=null) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(type).ifPresent(mob ->
                    e.getToolTip().add(net.minecraft.network.chat.Component.translatable("exile_core.heartblood.bound",
                            mob.getDescription()).withStyle(net.minecraft.ChatFormatting.AQUA)));
        });
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(CraftingRegistry.STUMP_BE.get(), StumpRenderer::new));
        modBus.addListener((TextureAtlasStitchedEvent e) -> {
            if (e.getAtlas().location().equals(InventoryMenu.BLOCK_ATLAS)) StumpRenderer.forgetSprites();
        });
        NeoForge.EVENT_BUS.addListener((ContainerScreenEvent.Render.Foreground e) -> {
            if (InventoryViews.of(e.getContainerScreen()) == null) return;
            for (Slot slot : e.getContainerScreen().getMenu().slots) {
                if (slot instanceof CraftingEvents.LockedSlot) BlockedSlot.draw(e.getGuiGraphics(), slot.x, slot.y);
            }
        });
    }

    public static void openRites(com.cybersicilian.exile_core.crafting.HeartbloodMessages.Panel panel) {
        HeartbloodScreen.show(panel);
    }

    public static void openRack(RackPayloads.Cards msg) {
        WorldBoards.open(new CardRack(msg));
    }
}

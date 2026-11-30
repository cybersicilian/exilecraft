package com.cybersicilian.exile_core.hints;

import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The triggers Exile Core fires for first-steps hints; see {@link ExileHints}. */
public final class HintEvents {
    /** How often the world-state triggers (night, hunger) are checked, in ticks. */
    private static final int POLL = 100;

    @SubscribeEvent
    public void onPickup(ItemEntityPickupEvent.Post event) {
        if (event.getPlayer() instanceof ServerPlayer player) {
            ExileHints.fire(player, "pickup", event.getOriginalStack());
        }
    }

    @SubscribeEvent
    public void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ExileHints.fire(player, "place", event.getPlacedBlock());
        }
    }

    @SubscribeEvent
    public void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.getCrafting().isEmpty()) {
            ExileHints.fire(player, "craft", event.getCrafting());
        }
    }

    @SubscribeEvent
    public void onEat(LivingEntityUseItemEvent.Finish event) {
        ItemStack used = event.getItem();
        if (event.getEntity() instanceof ServerPlayer player && used.has(DataComponents.FOOD)) {
            ExileHints.fire(player, "eat", used);
        }
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!event.isEndConquered() && event.getEntity() instanceof ServerPlayer player) {
            ExileHints.fire(player, "respawn", (String) null);
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ExileHints.forget(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ExileHints.tick(player);
        if (player.tickCount % POLL != 0 || player.isSpectator()) return;
        Level level = player.level();
        if (level.dimension() == Level.OVERWORLD && level.isNight() && (ExileHints.wants(player, "night")
                || com.cybersicilian.exile_core.progress.ProgressTriggers.listens(player, "night"))) {
            ExileHints.fire(player, "night", (String) null);
        }
        if (!player.isCreative() && (ExileHints.wants(player, "hungry")
                || com.cybersicilian.exile_core.progress.ProgressTriggers.listens(player, "hungry"))
                && ExileXp.of(player).calories().fraction() < ExileHints.hungryBelow()) {
            ExileHints.fire(player, "hungry", (String) null);
        }
    }
}

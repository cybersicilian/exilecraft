package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Inventory;
import com.cybersicilian.exile_core.data.ExileXp;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Keeps the client's copy of the open rows current, clears locked slots, and adds {@code /exile inventory}. */
public final class StorageEvents {
    private static final int EVICT_EVERY_TICKS = 20;

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) InventoryLock.sync(sp);
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) InventoryLock.sync(sp);
    }

    @SubscribeEvent
    public void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) InventoryLock.sync(sp);
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer sp && sp.tickCount % EVICT_EVERY_TICKS == 0) {
            InventoryLock.syncIfChanged(sp);
            InventoryLock.evict(sp);
        }
    }

    @SubscribeEvent
    public void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("exile")
                .then(Commands.literal("inventory")
                        .executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            int rows = InventoryLock.shownRows(p);
                            ctx.getSource().sendSuccess(() -> Component.translatable("exile_core.inventory.rows",
                                    rows, Inventory.MAIN_ROWS, Inventory.openSlots(rows)), false);
                            return rows;
                        })
                        .then(Commands.literal("rows").requires(src -> src.hasPermission(2))
                                .then(Commands.argument("rows", IntegerArgumentType.integer(0, Inventory.MAIN_ROWS))
                                        .executes(ctx -> {
                                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                                            int rows = IntegerArgumentType.getInteger(ctx, "rows");
                                            ExileXp.of(p).setInventoryRows(rows);
                                            InventoryLock.sync(p);
                                            InventoryLock.evict(p);
                                            int open = InventoryLock.shownRows(p);
                                            ctx.getSource().sendSuccess(() -> Component.translatable("exile_core.inventory.rows",
                                                    open, Inventory.MAIN_ROWS, Inventory.openSlots(open)), false);
                                            return rows;
                                        })))));
    }
}

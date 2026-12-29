package com.cybersicilian.exile_legends.emporium;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;

/** The shop is a single shared set. Even a creative visitor cannot dismantle another shopper's visit. */
final class ShopWards {
    private static final Map<ServerPlayer, Integer> LAST = new WeakHashMap<>();
    private ShopWards() {}
    private static boolean here(LevelAccessor level) {
        return level instanceof Level l && EmporiumRoom.inside(l);
    }

    static void install(IEventBus game) {
        game.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.LeftClickBlock e) -> {
            if (!here(e.getLevel())) return;
            e.setCanceled(true);
            if (e.getEntity() instanceof ServerPlayer p) story(p, e.getPos());
        });
        game.addListener(EventPriority.HIGHEST, (BlockEvent.BreakEvent e) -> {
            if (!here(e.getLevel())) return;
            e.setCanceled(true);
            if (e.getPlayer() instanceof ServerPlayer p) story(p, e.getPos());
        });
        game.addListener(EventPriority.HIGHEST, (BlockEvent.EntityPlaceEvent e) -> {
            if (here(e.getLevel())) e.setCanceled(true);
        });
        game.addListener(EventPriority.HIGHEST, (ExplosionEvent.Detonate e) -> {
            if (here(e.getLevel())) {
                e.getAffectedBlocks().clear();
                e.getAffectedEntities().clear();
            }
        });
        game.addListener((PistonEvent.Pre e) -> { if (here(e.getLevel())) e.setCanceled(true); });
        game.addListener((BlockEvent.FluidPlaceBlockEvent e) -> { if (here(e.getLevel())) e.setCanceled(true); });
        game.addListener((BlockEvent.FarmlandTrampleEvent e) -> { if (here(e.getLevel())) e.setCanceled(true); });
        game.addListener((PlayerInteractEvent.RightClickItem e) -> {
            if (here(e.getLevel())) e.setCanceled(true);
        });
    }

    static void story(ServerPlayer p, BlockPos at) {
        if (p.tickCount - LAST.getOrDefault(p, -100) < 55) return;
        LAST.put(p, p.tickCount);
        String subject = MeatLabRoom.LAB.contains(at.getCenter()) ? "lab" : EmporiumRoom.isExit(at) ? "door" : at.getY() <= EmporiumRoom.FLOOR ? "floor"
                : at.getX() < -5 ? "west" : at.getX() > 5 ? "east" : RhevTalk.counter(at) ? "glass"
                : at.getY() >= EmporiumRoom.EAVES ? "moon" : "shelf";
        p.displayClientMessage(Component.translatable("message.exile_legends.rhev.ward." + subject + "."
                + p.getRandom().nextInt(3)), true);
    }
}

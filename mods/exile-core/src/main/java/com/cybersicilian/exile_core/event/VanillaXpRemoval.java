package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.compat.XpBridge;
import com.cybersicilian.exile_core.compat.resonance.ExperienceLanterns;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;

/**
 * The pack has no vanilla XP (design bible: What the pack removes). Orbs never spawn and the player's XP bar
 * never moves; enchanting and anvils are paid in Resonance by Exile Tinkers instead. While Exile Tinkers' bridge has a
 * player open ({@link XpBridge}), their XP and level changes go through so the bridged screen can charge them.
 * The XP itself is not wasted: near an Experience Lantern it becomes Liquid Resonance (Ian, 2026-12-05).
 */
public final class VanillaXpRemoval {
    /** No orb joins; what it carried fills a nearby Experience Lantern as Liquid Resonance ({@link ExperienceLanterns}). */
    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof ExperienceOrb orb)) return;
        if (event.getLevel() instanceof ServerLevel level) ExperienceLanterns.harvest(level, orb.position(), orb.getValue());
        event.setCanceled(true);
    }

    @SubscribeEvent
    public void onXpChange(PlayerXpEvent.XpChange event) {
        if (!XpBridge.isOpen(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onLevelChange(PlayerXpEvent.LevelChange event) {
        if (!XpBridge.isOpen(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onPickup(PlayerXpEvent.PickupXp event) {
        event.setCanceled(true);
        event.getOrb().discard();
    }
}

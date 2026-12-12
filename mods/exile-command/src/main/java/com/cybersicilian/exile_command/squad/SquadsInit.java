package com.cybersicilian.exile_command.squad;

import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Squads (#1049): the daily upkeep, and a member that dies or is discarded leaves its squad (one unloaded stays). */
public final class SquadsInit {
    private SquadsInit() {
    }

    public static void init(IEventBus modBus, IEventBus game) {
        modBus.addListener((RegisterGameTestsEvent e) -> {
            e.register(SquadGameTest.class);
            e.register(GunCrewGameTest.class);
        });
        game.addListener((ServerTickEvent.Post e) -> Payday.onTick(e));
        game.addListener(SquadsInit::onLeave);
    }

    private static void onLeave(EntityLeaveLevelEvent e) {
        Entity mob = e.getEntity();
        if (!(mob instanceof net.minecraft.world.entity.PathfinderMob) || mob.level().isClientSide() || mob.getServer() == null || mob.getRemovalReason() == null
                || !mob.getRemovalReason().shouldDestroy()) return;
        SquadData data = SquadData.get(mob.getServer());
        if (data.find(mob.getUUID()).isPresent()) data.leave(mob.getUUID());
    }
}

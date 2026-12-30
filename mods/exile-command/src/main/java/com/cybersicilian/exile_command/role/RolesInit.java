package com.cybersicilian.exile_command.role;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/** Autopilot roles: the one line {@code ExileCommand} calls. */
public final class RolesInit {
    private RolesInit() {
    }

    public static void init(IEventBus modBus, IEventBus game) {
        modBus.addListener((RegisterGameTestsEvent e) -> {
            e.register(RoleGameTest.class);
            e.register(StationHandGameTest.class);
            e.register(DayHireGameTest.class);
            e.register(CrateHaulGameTest.class);
            e.register(WoodlotGameTest.class);
            e.register(HiredDistrictGameTest.class);
            e.register(FieldGameTest.class);
            e.register(MineGameTest.class);
            e.register(PastureGameTest.class);
            e.register(RoadGameTest.class);
            e.register(PegGameTest.class);
            e.register(com.cybersicilian.exile_command.role.work.RealWorkGameTest.class);
            e.register(com.cybersicilian.exile_command.role.work.LampRoundGameTest.class);
            e.register(com.cybersicilian.exile_command.role.work.CartRunGameTest.class);
            e.register(com.cybersicilian.exile_command.role.work.JobsGameTest.class);
            e.register(com.cybersicilian.exile_command.role.work.FoundingCargoGameTest.class);
            e.register(com.cybersicilian.exile_command.role.growth.CommissionGameTest.class);
            e.register(com.cybersicilian.exile_command.role.growth.CommissionRoomsGameTest.class);
            if (net.neoforged.fml.ModList.get().isLoaded("exile_commons"))
                e.register(com.cybersicilian.exile_command.role.growth.FoundingGameTest.class);
        });
        if (net.neoforged.fml.ModList.get().isLoaded("exile_commons")) {
            com.cybersicilian.exile_command.role.work.RealWork.install();
            com.cybersicilian.exile_command.compat.CavernClock.install(); // cavern towns live by their lamp-day (#2758)
        }
        game.addListener((AddReloadListenerEvent e) -> e.addListener(RoleDefaults.INSTANCE));
        game.addListener(RoleGoal::onJoin);
        game.addListener(RoleGoal::onDeath);
        game.addListener(com.cybersicilian.exile_command.role.work.DistrictYields::onLevelTick);
        game.addListener(DamageHooks::onDetonate);
        game.addListener(DamageHooks::onPlace);
    }
}

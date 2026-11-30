package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.InterModComms;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.InterModEnqueueEvent;

/**
 * Finding places trains Exploration: Exile Wilderness works out what a find is worth (its regions, rivers, peaks,
 * villages and landmarks; docs/worldgen.md, Named geography) and calls this award, handed over by IMC so neither mod
 * needs the other to build. The XP goes through ExileXp like every other award (meals, home, calories).
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class WildernessExploration {
    private WildernessExploration() {
    }

    @SubscribeEvent
    static void enqueue(InterModEnqueueEvent event) {
        if (ModList.get().isLoaded("exile_wilderness")) {
            InterModComms.sendTo("exile_wilderness", "exploration_xp",
                    () -> (BiConsumer<ServerPlayer, Double>) (player, xp) -> ExileXp.award(player, Skill.EXPLORATION, xp));
        }
    }
}

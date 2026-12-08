package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.world.structure.Descents;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.FoundryKeeperEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * The north pole's way down as a way a cavern town's guide can sell (#2764; docs/globe.md § The poles): the Descent
 * gate at the bottom of the Sunken Foundry, once the Foundry is built, at the spot beside the dais where the Ascent
 * sets you down. Kind {@value #OPEN} once the Foundry Keeper has fallen, {@value #SEALED} before, so the slip says
 * the gate is still shut. Told to Exile Core's {@link Descents}.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class DescentWay {
    static final String OPEN = "descent", SEALED = "descent_sealed";

    private DescentWay() {
    }

    @SubscribeEvent
    static void onSetup(FMLCommonSetupEvent e) {
        Descents.register(DescentWay::near);
    }

    static List<Descents.Way> near(ServerLevel level, BlockPos from) {
        if (!level.dimension().equals(Level.OVERWORLD)) return List.of();
        FoundryData town = FoundryData.get(level.getServer());
        if (!town.foundryBuilt()) return List.of();
        String kind = town.hasFlag(FoundryKeeperEntity.FLAG) ? OPEN : SEALED;
        return List.of(new Descents.Way(kind, Level.OVERWORLD.location(), town.descentPos().offset(-3, 0, 0)));
    }
}

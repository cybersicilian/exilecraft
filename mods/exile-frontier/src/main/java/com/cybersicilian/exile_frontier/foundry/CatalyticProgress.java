package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.chemistry.catalysis.CatalyticPlant;
import com.cybersicilian.exile_frontier.ExileFrontier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/** Keep the world's progression ledger in Frontier, including for unattended factories. */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class CatalyticProgress {
    private CatalyticProgress() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent event) {
        CatalyticPlant.progression((level, flag) -> FoundryData.get(level.getServer()).hasFlag(flag));
    }
}

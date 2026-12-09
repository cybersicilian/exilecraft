package com.cybersicilian.exile_frontier.demo;

import com.cybersicilian.exile_core.demo.DemoStates;
import com.cybersicilian.exile_core.demo.DemoStates.Result;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.corpse.LootedCorpseBlock;
import com.cybersicilian.exile_frontier.foundry.FoundryDemo;
import com.cybersicilian.exile_frontier.ziggurat.ZigguratDemo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Frontier's demo states for the process test kits (#2564, {@link DemoStates}): a Wake corpse carrying its loot table,
 * and the run's state the gate kits need (#2573): the Foundry Keeper fallen (Descent gate, Keeper's Seal), the landing
 * below (Ascent gate) and a ziggurat run with floor 1 cleared (Egress Stone).
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class FrontierDemoStates {
    /** What a corpse in the Wake carries (WakeLibrary's door corpse). */
    static final ResourceKey<LootTable> WAKE_CORPSE = ResourceKey.create(Registries.LOOT_TABLE, ExileFrontier.id("chests/wake_corpse"));

    private FrontierDemoStates() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        DemoStates.register("wake_corpse", FrontierDemoStates::wakeCorpse);
        DemoStates.register("keeper_fallen", FoundryDemo::keeperFallen);
        DemoStates.register("foundry_landing", FoundryDemo::landing);
        DemoStates.register("ziggurat_run", ZigguratDemo::run);
    }

    /** A corpse two blocks ahead, facing the tester, with a roll of the Wake's corpse table for each player. */
    private static Result wakeCorpse(ServerPlayer p) {
        BlockPos at = p.blockPosition().relative(p.getDirection(), 2);
        if (!p.serverLevel().getBlockState(at).canBeReplaced()) return Result.no("No room for a corpse two blocks ahead.");
        LootedCorpseBlock.place(p.serverLevel(), at, p.getDirection().getOpposite(), WAKE_CORPSE);
        return Result.ok("A Wake corpse lies before you.");
    }
}

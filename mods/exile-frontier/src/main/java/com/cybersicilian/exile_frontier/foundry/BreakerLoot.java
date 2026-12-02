package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.mojang.serialization.MapCodec;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Uses the same registered breaker tests for drops as for mining speed. */
public final class BreakerLoot implements LootItemCondition {
    private static final MapCodec<BreakerLoot> CODEC = MapCodec.unit(BreakerLoot::new);
    private static final DeferredRegister<LootItemConditionType> TYPES =
            DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, ExileFrontier.MOD_ID);
    private static final java.util.function.Supplier<LootItemConditionType> TYPE =
            TYPES.register("foundry_breaker", () -> new LootItemConditionType(CODEC));

    public static void register(IEventBus bus) { TYPES.register(bus); }
    @Override public LootItemConditionType getType() { return TYPE.get(); }
    @Override public Set<LootContextParam<?>> getReferencedContextParams() { return Set.of(LootContextParams.TOOL); }
    @Override public boolean test(LootContext context) {
        ItemStack tool = context.getParamOrNull(LootContextParams.TOOL);
        return tool != null && FoundryStone.isBreaker(tool);
    }
}

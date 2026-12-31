package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Some fields produce only food, or a shared ingredient that cannot sow the original crop. A ripe harvest
 * there returns one seed alongside the produce. Replanting spends it. An ordinary break keeps it.
 * A crop that already returned its seed keeps that roll, including its genes. Empty rolls stay empty.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class HarvestSeed extends LootModifier {
    private static final MapCodec<HarvestSeed> CODEC =
            RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, HarvestSeed::new));
    static final TagKey<Block> SEEDED = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "harvest/return_seed"));

    private HarvestSeed(LootItemCondition[] conditions) {
        super(conditions);
    }

    @SubscribeEvent
    static void register(RegisterEvent event) {
        event.register(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS,
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "harvest_seed"), () -> CODEC);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        var state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        if (state == null || !state.is(SEEDED) || !(state.getBlock() instanceof CropBlock crop)
                || !crop.isMaxAge(state) || loot.isEmpty()) return loot;
        var origin = context.getParamOrNull(LootContextParams.ORIGIN);
        if (origin == null || !crop.getLootTable().location().equals(context.getQueriedLootTableId())) return loot;
        var seed = crop.getCloneItemStack(context.getLevel(), BlockPos.containing(origin), state);
        if (seed.isEmpty()) return loot;
        boolean produce = false;
        for (var stack : loot) {
            if (stack.isEmpty()) continue;
            if (ItemStack.isSameItem(stack, seed)) return loot;
            produce = true;
        }
        if (produce) loot.add(seed.copyWithCount(1));
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}

package com.cybersicilian.exile_core.loot;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.progress.CutItems;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * An authored supply slot can draw on a neighbouring mod without making the whole loot table depend on it.
 * Keep the original item and count if the supplier is missing. Put the amount roll before this function,
 * and the recipient's date and any chance on its ordinary loot conditions.
 */
public final class FieldSupply extends LootItemConditionalFunction {
    private static final MapCodec<FieldSupply> CODEC = RecordCodecBuilder.mapCodec(i -> commonFields(i).and(i.group(
            ResourceLocation.CODEC.fieldOf("item").forGetter(f -> f.item),
            Codec.intRange(1, 8).fieldOf("limit").forGetter(f -> f.limit))).apply(i, FieldSupply::new));
    private static final DeferredRegister<LootItemFunctionType<?>> FUNCTIONS =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, ExileCore.MODID);
    private static final DeferredHolder<LootItemFunctionType<?>, LootItemFunctionType<FieldSupply>> TYPE =
            FUNCTIONS.register("field_supply", () -> new LootItemFunctionType<>(CODEC));

    private final ResourceLocation item;
    private final int limit;

    FieldSupply(List<LootItemCondition> conditions, ResourceLocation item, int limit) {
        super(conditions);
        this.item = item;
        this.limit = limit;
    }

    static void register(IEventBus modBus) { FUNCTIONS.register(modBus); }

    @Override
    public LootItemFunctionType<FieldSupply> getType() { return TYPE.get(); }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        return supply(stack);
    }

    ItemStack supply(ItemStack stack) {
        if (stack.isEmpty() || !stack.getComponentsPatch().isEmpty()) return stack;
        var target = BuiltInRegistries.ITEM.getOptional(item);
        if (target.isEmpty()) return stack;
        ItemStack replacement = new ItemStack(target.get());
        if (replacement.isEmpty() || CutItems.cut(replacement)) return stack;
        replacement.setCount(Math.min(stack.getCount(), Math.min(limit, replacement.getMaxStackSize())));
        return replacement;
    }
}

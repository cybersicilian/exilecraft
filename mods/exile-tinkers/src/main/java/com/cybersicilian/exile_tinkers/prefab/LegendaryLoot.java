package com.cybersicilian.exile_tinkers.prefab;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.forge.ForgedTools;
import com.cybersicilian.exile_tinkers.modifier.TinkersModifiers;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/** Grades a material-bearing loot tool after Tinkers' add_tool_data function. */
public final class LegendaryLoot extends LootItemConditionalFunction {
    private static final DeferredRegister<LootItemFunctionType<?>> FUNCTIONS =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, ExileTinkers.MODID);
    public static final MapCodec<LegendaryLoot> CODEC = RecordCodecBuilder.mapCodec(i -> commonFields(i).apply(i, LegendaryLoot::new));
    private static final Supplier<LootItemFunctionType<LegendaryLoot>> TYPE =
            FUNCTIONS.register("legendary_grade", () -> new LootItemFunctionType<>(CODEC));

    private LegendaryLoot(List<LootItemCondition> conditions) { super(conditions); }
    public static void register(IEventBus bus) { FUNCTIONS.register(bus); }
    @Override public LootItemFunctionType<LegendaryLoot> getType() { return TYPE.get(); }

    @Override protected ItemStack run(ItemStack stack, LootContext context) {
        return grade(stack, context.getRandom());
    }

    /** Grades a found or bought legendary: Fine 60%, Superior 35%, Masterwork 5% (with a socket). Also Artefacts'. */
    public static ItemStack grade(ItemStack stack, RandomSource random) {
        if (!ToolStack.isInitialized(stack)) return stack;
        int roll = random.nextInt(100);
        ForgeQuality grade = roll < 60 ? ForgeQuality.FINE : roll < 95 ? ForgeQuality.SUPERIOR : ForgeQuality.MASTERWORK;
        ToolStack tool = ToolStack.from(stack);
        tool.addModifier(ForgedTools.qualityModifier(grade), 1);
        if (grade == ForgeQuality.MASTERWORK) tool.addModifier(TinkersModifiers.SOCKET, 1);
        tool.rebuildStats();
        tool.updateStack(stack);
        return stack;
    }
}

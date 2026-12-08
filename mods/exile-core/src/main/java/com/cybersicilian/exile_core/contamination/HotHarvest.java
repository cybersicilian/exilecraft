package com.cybersicilian.exile_core.contamination;

import com.cybersicilian.exile.rules.world.Contamination;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.GrownWhere;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * What grows or grazes on contaminated land carries it (#2767): the global loot modifier
 * {@code exile_core:hot_harvest} puts {@link Contamination#foodLoad} of the chunk's level ({@link ContaminationRegistry#LOAD})
 * on each item a crop ({@link GrownWhere#TAINTABLE}, the crops air taint reaches too) drops there, and on each food item
 * an animal killed there drops. Every harvest rolls the crop's loot table, so breaking it, right-click harvest and
 * Create's harvester agree. A crop's own seed stays clean unless it is food (a potato); an animal's hide and wool stay
 * clean. An animal that grazed hot land carries its body load ({@link GrazeDose}, #2798) wherever it dies: its meat
 * takes the land's load or its own, whichever is more. Eating a load doses ({@link LandContamination#eat}).
 */
public final class HotHarvest extends LootModifier {
    public static final MapCodec<HotHarvest> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, HotHarvest::new));

    static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ExileCore.MODID);

    static {
        LOOT_MODIFIERS.register("hot_harvest", () -> CODEC);
    }

    HotHarvest(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
        if (origin == null || loot.isEmpty()) return loot;
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        Entity dead = context.getParamOrNull(LootContextParams.THIS_ENTITY);
        Item seed;
        if (state != null) {
            if (!state.is(GrownWhere.TAINTABLE)) return loot;
            seed = state.getBlock().asItem();
        } else if (GrazeDose.bodied(dead) && context.hasParam(LootContextParams.DAMAGE_SOURCE)) {   // mod livestock too (#2822)
            seed = null;   // butchered: only the food carries it
        } else {
            return loot;
        }
        double each = Contamination.foodLoad(LandContamination.at(context.getLevel(), BlockPos.containing(origin)));
        if (seed == null) each = Math.max(each, GrazeDose.of((Mob) dead, LandContamination.now(context.getLevel())));
        if (each <= 0) return loot;
        for (ItemStack stack : loot) {
            boolean food = FoodStacks.food(stack) != null;
            if (food || (seed != null && !stack.is(seed))) LandContamination.carry(stack, each * stack.getCount());
        }
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
}

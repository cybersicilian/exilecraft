package com.cybersicilian.exile_core.rockhound;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Rolls the specimen table when a player breaks a block by hand with a pick (#315): every row that fits the block,
 * the depth and the biome rolls its chance, and a find adds the specimen to the drops and pays its first-find XP.
 */
final class SpecimenModifier extends LootModifier {
    static final MapCodec<SpecimenModifier> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, SpecimenModifier::new));

    SpecimenModifier(LootItemCondition[] conditions) { super(conditions); }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
        ItemStack tool = context.getParamOrNull(LootContextParams.TOOL);
        Entity breaker = context.getParamOrNull(LootContextParams.THIS_ENTITY);
        if (state == null || origin == null || tool == null || !(breaker instanceof ServerPlayer player) || player instanceof FakePlayer) return loot;
        if (!tool.canPerformAction(ItemAbilities.PICKAXE_DIG)) return loot;
        BlockPos pos = BlockPos.containing(origin);
        var biome = context.getLevel().getBiome(pos);
        for (SpecimenTable.Row row : SpecimenTable.rows()) {
            if (!row.fits(state, pos, biome) || !Specimens.rolls(row, context.getRandom())) continue;
            loot.add(new ItemStack(BuiltInRegistries.ITEM.get(row.result())));
            Specimens.found(player, row);
            Beats.beat(player, WorkBeat.EXAMINE, "field");   // the body's beat (#2884)
        }
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
}

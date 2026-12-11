package com.cybersicilian.exile_core.rockhound;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Rolls the specimen table when a player breaks a block by hand (#315): every row that fits the block, the depth, the
 * biome and the ring, broken with the row's tool (a pick, or a shovel for peat, #1806), rolls its chance, and a find
 * adds the specimen to the drops and pays its first-find XP. A gem row finds its gem uncut at a rolled purity, and a
 * Heartstone row rolls only on a vein's heart broken by the perk's holder ({@link GemFinds}, #1512).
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
        BlockPos pos = BlockPos.containing(origin);
        ServerLevel level = context.getLevel();
        var biome = level.getBiome(pos);
        for (SpecimenTable.Row row : SpecimenTable.rows()) {
            if (!row.fits(state, pos, biome) || !row.dugWith(tool) || !row.inRing(level, pos)) continue;
            if (row.heart() > 0 && !GemFinds.heart(player, level, pos, row)) continue;
            if (!Specimens.rolls(row, context.getRandom())) continue;
            if (row.itself()) {   // the block is the find: its own drops stand, the first find pays (#3072)
                Specimens.found(player, row);
                Beats.beat(player, WorkBeat.EXAMINE, "field");
                continue;
            }
            ItemStack find = find(player, level, pos, row, context.getRandom());
            if (find.isEmpty()) continue;   // a gem this game hasn't got
            loot.add(find);
            Specimens.found(player, row);
            Beats.beat(player, WorkBeat.EXAMINE, "field");   // the body's beat (#2884)
        }
        return loot;
    }

    /** What a row finds here: its gem uncut at a rolled purity, or its rough or specimen; empty for an item this game hasn't got. */
    static ItemStack find(ServerPlayer player, ServerLevel level, BlockPos pos, SpecimenTable.Row row, net.minecraft.util.RandomSource random) {
        return row.gem() != null ? GemFinds.cut(player, level, pos, row, random) : new ItemStack(BuiltInRegistries.ITEM.get(row.result()));
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
}

package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.crafting.RackHost;
import com.cybersicilian.exile_core.keep.KeepsState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Alchemy bench's block entity: it holds nothing, and is here so the bench can stand up the recipe-card rack
 * ({@link RackHost}) as the apothecary's hub (Ian, 2026-12-03). Picks go to {@link ApothecaryBench#pick}.
 */
@KeepsState.Exempt("keeps nothing: it only stands up the recipe-card rack")
public final class AlchemyBenchBlockEntity extends BlockEntity implements RackHost {
    public AlchemyBenchBlockEntity(BlockPos pos, BlockState state) { super(AlchemyRegistry.BENCH_BE.get(), pos, state); }

    @Override
    public void pickCard(ServerPlayer player, ResourceLocation recipe, boolean max) {
        ApothecaryBench.pick(player, worldPosition, recipe, max);
    }
}

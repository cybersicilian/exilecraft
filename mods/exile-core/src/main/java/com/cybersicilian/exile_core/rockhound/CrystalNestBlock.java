package com.cybersicilian.exile_core.rockhound;

import com.cybersicilian.exile_core.hints.GameplayDiscovery;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;

/**
 * A crystal nest (#1513): a gem pocket's cluster of its gem, set on a face like an amethyst cluster. It shows its gem's
 * rough ({@link CrystalNestBlockEntity}, drawn by the client's renderer) and lights the pocket. Broken by hand with a
 * pick it gives one rough of its gem ({@link NestFind#found}); Fortune does nothing, and anything else that breaks it
 * (an explosion, a machine, a bare hand) gets nothing, so it has no loot table.
 */
public class CrystalNestBlock extends AmethystClusterBlock implements EntityBlock {
    public CrystalNestBlock(Properties props) { super(7, 3, props); }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CrystalNestBlockEntity(pos, state); }

    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state, @Nullable BlockEntity be, ItemStack tool) {
        player.awardStat(Stats.BLOCK_MINED.get(this));
        player.causeFoodExhaustion(0.005f);
        if (level instanceof ServerLevel server && player instanceof ServerPlayer finder && tool.canPerformAction(ItemAbilities.PICKAXE_DIG)
                && be instanceof CrystalNestBlockEntity nest) {
            nest.find().map(f -> f.found(finder, server, pos, server.random)).filter(s -> !s.isEmpty())
                    .ifPresent(s -> {
                        popResource(level, pos, s);
                        GameplayDiscovery.GEMS.record(finder);
                    });
        }
    }
}

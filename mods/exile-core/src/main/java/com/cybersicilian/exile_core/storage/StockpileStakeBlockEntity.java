package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.keep.KeepsState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The old stockpile stake's block entity, kept registered so worlds with stakes still load. Stockpiles are now
 * roped stick posts (Ian, 29 Nov 2026), so a loaded stake queues itself to become a stick post on the next tick
 * ({@link StockpileWatcher}); its old stockpile is unmarked and the blocks stay. Its old save keys
 * ({@code partner}, {@code height}) are simply ignored.
 */
@KeepsState.Exempt("An old stake that turns into a stick post as soon as it loads; it holds nothing.")
public final class StockpileStakeBlockEntity extends BlockEntity {
    public StockpileStakeBlockEntity(BlockPos pos, BlockState state) {
        super(StorageRegistry.STAKE_BE.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel sl) StockpileWatcher.convertOldStake(sl, worldPosition);
    }
}

package com.cybersicilian.exile_core.multiblock.storehouse;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile.rules.multiblock.MultiblockMatch;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlockEntity;
import com.cybersicilian.exile_core.storage.StockpileData;
import com.cybersicilian.exile_core.storage.StockpileWatcher;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The storehouse's brain (design bible: Storage, Multiblocks): while its structure is formed, the interior floor is a
 * stockpile in the one stockpile system ({@link StockpileData#addFixed}), so {@code ExileServices.stockpiles()} sees,
 * takes from and puts into it like any other; its density is the definition's {@code per_cell} plus the addons'. When
 * the structure breaks the stockpile is forgotten and the blocks piled in it stay where they are.
 */
@KeepsState.Exempt("The storehouse keeps its stockpile in the world (StockpileData) and its shape is re-read from the structure; nothing travels on its item.")
public final class StorehouseControllerBlockEntity extends MultiblockControllerBlockEntity {
    public static final ResourceLocation DEFINITION = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "storehouse");

    public StorehouseControllerBlockEntity(BlockPos pos, BlockState state) {
        super(StorehouseRegistry.CONTROLLER_BE.get(), pos, state, DEFINITION);
    }

    @Override
    protected void onFormed(MultiblockMatch match) { register(); }

    @Override
    protected void onUpdated(MultiblockMatch match) { register(); }

    @Override
    protected void onUnformed() {
        if (level instanceof ServerLevel sl) StockpileData.get(sl).removeByStake(worldPosition);
    }

    private void register() {
        if (!(level instanceof ServerLevel sl)) return;
        var def = definition();
        if (def.isEmpty()) return;
        StorehouseConfig cfg = StorehouseConfig.of(def.get());
        List<BlockPos> interior = cells(cfg.interiorKey());
        if (interior.isEmpty()) {
            ExileCore.LOGGER.error("Storehouse at {}: definition {} has no cells for interior key '{}'", worldPosition, DEFINITION, cfg.interiorKey());
            return;
        }
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (BlockPos p : interior) {
            x0 = Math.min(x0, p.getX()); x1 = Math.max(x1, p.getX());
            y0 = Math.min(y0, p.getY()); y1 = Math.max(y1, p.getY());
            z0 = Math.min(z0, p.getZ()); z1 = Math.max(z1, p.getZ());
        }
        Stockpiles.Area area = StockpileData.get(sl).addFixed(worldPosition, x0, z0, x1, z1, y0, y1 - y0 + 1, cfg.perCell(addons()));
        StockpileWatcher.recompute(sl, area);
    }
}

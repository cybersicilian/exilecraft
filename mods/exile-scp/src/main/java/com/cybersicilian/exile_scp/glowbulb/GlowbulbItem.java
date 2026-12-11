package com.cybersicilian.exile_scp.glowbulb;

import com.cybersicilian.exile_scp.ScpRegistry;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A picked glowbulb (#1059). Set on soil it is planted and grows into a new plant ({@link GlowbulbBushBlock}); set on
 * anything else it is a light that wilts ({@link GlowbulbBlock}).
 */
public class GlowbulbItem extends BlockItem {
    public GlowbulbItem(Block bulb, Properties props) {
        super(bulb, props);
    }

    @Override
    @Nullable
    protected BlockState getPlacementState(BlockPlaceContext ctx) {
        BlockState plant = ScpRegistry.GLOWBULB_BUSH.get().defaultBlockState();
        if (plant.canSurvive(ctx.getLevel(), ctx.getClickedPos())) return plant;
        return super.getPlacementState(ctx);
    }
}

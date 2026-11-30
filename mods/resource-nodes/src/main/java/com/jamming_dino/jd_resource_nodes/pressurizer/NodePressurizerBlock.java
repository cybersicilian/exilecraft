package com.jamming_dino.jd_resource_nodes.pressurizer;

import com.jamming_dino.jd_resource_nodes.ResourceNodes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The node pressurizer (Act 7; Satisfactory's resource well pressurizer). Placed against a node or a spent node, it
 * takes FE on any face and burns it to take strain off every node it touches. Friendsgiving fork (FORK.md, change 3).
 */
public class NodePressurizerBlock extends Block implements EntityBlock {
    public NodePressurizerBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new NodePressurizerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ResourceNodes.NODE_PRESSURIZER_BE.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> NodePressurizerBlockEntity.tick(lvl, pos, (NodePressurizerBlockEntity) be);
    }
}

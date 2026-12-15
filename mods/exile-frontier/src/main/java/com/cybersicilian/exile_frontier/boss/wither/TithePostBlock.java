package com.cybersicilian.exile_frontier.boss.wither;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * A Tithe Post's skull bracket (docs/bosses/10-wither.md): {@link #LIT} while the post will take a brand, dark for
 * the 400 ticks after it has banked one. The fight keeps its state; standing on the 3×3 plate at its foot for 20
 * ticks banks the brand you hold.
 */
public class TithePostBlock extends Block {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public TithePostBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }
}

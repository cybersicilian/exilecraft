package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.ColdSpot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** NeoForge asks the source block for its position-dependent emission. */
@Mixin({TorchBlock.class, CandleBlock.class})
abstract class ColdLightMixin extends Block {
    protected ColdLightMixin(Properties properties) { super(properties); }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return ColdSpot.emission(level, pos, state.getLightEmission());
    }
}

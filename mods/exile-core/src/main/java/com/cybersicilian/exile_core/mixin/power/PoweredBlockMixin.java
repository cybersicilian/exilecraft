package com.cybersicilian.exile_core.mixin.power;

import com.cybersicilian.exile_core.power.PowerCells;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PoweredBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Block of Redstone becomes a decaying cell ({@link PowerCells}): a charge property (default full), a signal equal
 * to the charge, decay on random ticks while charged, and word to neighbouring switches when it comes, goes or runs flat.
 */
@Mixin(PoweredBlock.class)
abstract class PoweredBlockMixin extends Block {
    private PoweredBlockMixin(Properties properties) {
        super(properties);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void exile$fullByDefault(Properties properties, CallbackInfo ci) {
        if (defaultBlockState().hasProperty(PowerCells.CHARGE)) registerDefaultState(defaultBlockState().setValue(PowerCells.CHARGE, PowerCells.FULL));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PowerCells.CHARGE);
    }

    @Inject(method = "getSignal", at = @At("HEAD"), cancellable = true)
    private void exile$signalIsCharge(BlockState state, BlockGetter level, BlockPos pos, Direction side, CallbackInfoReturnable<Integer> cir) {
        if (state.hasProperty(PowerCells.CHARGE)) cir.setReturnValue(state.getValue(PowerCells.CHARGE));
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return PowerCells.charge(state) > 0;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        PowerCells.randomTick(state, level, pos, random);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        PowerCells.placed(state, level, pos, oldState);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        PowerCells.removed(state, level, pos, newState);
    }
}

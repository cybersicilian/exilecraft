package com.cybersicilian.exile_command.mixin;

import com.cybersicilian.exile_command.role.DamageHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Burnt's fire takes a block through its own procedures (smoldering, blazing, ember, char, collapse), never through
 * {@code FireBlock.checkBurnOut}, so {@link FireBurnOutMixin} never sees it (#3068). Every one of those procedures ends
 * in a plain {@code setBlock} to a block of Burnt's own: the first time a block that is not Burnt's turns into one,
 * the town records the block that stood there ({@link DamageHooks#charred}). Later stages are Burnt's blocks already
 * and record nothing. Targets vanilla's {@code Level}, so it needs no Burnt jar; without Burnt it is one boolean.
 */
@Mixin(Level.class)
public abstract class BurntCharMixin {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD"))
    private void exile_command$charred(BlockPos pos, BlockState next, int flags, int recursionLeft,
                                       CallbackInfoReturnable<Boolean> cir) {
        DamageHooks.charred((Level) (Object) this, pos, next);
    }
}

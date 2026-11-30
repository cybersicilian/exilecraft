package com.cybersicilian.exile_command.mixin;

import com.cybersicilian.exile_command.role.DamageHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fire burning a block out (it turns to fire or is gone) is a loss the town records, as a mob's or a blast's is
 * (#900): recorded just before {@code checkBurnOut} replaces the block.
 */
@Mixin(FireBlock.class)
public abstract class FireBurnOutMixin {
    @Inject(method = "checkBurnOut(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;ILnet/minecraft/util/RandomSource;ILnet/minecraft/core/Direction;)V", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z")})
    private void exile_command$record(Level level, BlockPos pos, int chance, RandomSource random, int age, Direction face,
                                      CallbackInfo ci) {
        DamageHooks.burnsOut(level, pos);
    }
}

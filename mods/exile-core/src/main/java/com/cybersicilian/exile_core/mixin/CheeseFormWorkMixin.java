package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.kitchen.SurfaceWork;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Pressing cheese in Meadow's cheese form trains Cooking (#708): an empty-hand use (crank, or take the pressed
 * wheel) opens the work for its player ({@link SurfaceWork}); {@link CheeseFormTakeMixin} pays on the take.
 * Pseudo and {@code require = 0}: skipped without Meadow.
 */
@Pseudo
@Mixin(targets = "net.satisfy.meadow.core.block.CheeseFormBlock")
abstract class CheeseFormWorkMixin {
    @Inject(method = "useWithoutItem", at = @At("HEAD"), require = 0)
    private void exile$useBegins(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit,
                                 CallbackInfoReturnable<InteractionResult> cir) { SurfaceWork.begin(player); }

    @Inject(method = "useWithoutItem", at = @At("RETURN"), require = 0)
    private void exile$useEnds(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit,
                               CallbackInfoReturnable<InteractionResult> cir) { SurfaceWork.end(); }
}

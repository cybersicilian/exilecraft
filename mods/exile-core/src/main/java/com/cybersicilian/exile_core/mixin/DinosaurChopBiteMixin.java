package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.FoodBites;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Alex's Caves' placed dinosaur chops (raw and cooked) are eaten in four bites, each feeding vanilla hunger straight
 * from the block. Each bite that went through also feeds a quarter of the chop from Core's food table
 * ({@link FoodBites}, #2647). Pseudo and {@code require = 0}, as {@link DyeVatMixin}.
 */
@Pseudo
@Mixin(targets = "com.github.alexmodguy.alexscaves.server.block.DinosaurChopBlock")
abstract class DinosaurChopBiteMixin {
    private static final int BITES = 4;   // its BITES property runs 0 to 3, and the fourth bite leaves a bone

    @Inject(method = "eat", at = @At("RETURN"), require = 0)
    private void exile$bite(LevelAccessor level, BlockPos pos, BlockState state, Player player,
                            CallbackInfoReturnable<InteractionResult> cir) {
        if (player instanceof ServerPlayer sp && cir.getReturnValue().consumesAction()) {
            FoodBites.bite(sp, new ItemStack(state.getBlock()), BITES);
        }
    }
}

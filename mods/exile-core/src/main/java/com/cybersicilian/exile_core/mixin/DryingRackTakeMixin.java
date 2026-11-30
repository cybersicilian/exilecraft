package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.campfire.DryingRackTakes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Twilight Forest's drying rack handing over what hangs on it: a finished product is stamped and pays its taker
 * Cooking XP ({@link DryingRackTakes}, #169). Pseudo and {@code require = 0}, as {@link DryingRackWeatherMixin}.
 */
@Pseudo
@Mixin(targets = "twilightforest.block.entity.DryingRackBlockEntity")
abstract class DryingRackTakeMixin extends BlockEntity {
    @Shadow
    protected boolean drying;

    @Shadow
    private ItemStack stack;

    private DryingRackTakeMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Inject(method = "takeTheItem", at = @At("HEAD"), require = 0)
    private void exile$taken(CallbackInfoReturnable<ItemStack> cir) {
        if (drying || level == null || level.isClientSide()) return;
        DryingRackTakes.taken(level, worldPosition, stack);
    }
}

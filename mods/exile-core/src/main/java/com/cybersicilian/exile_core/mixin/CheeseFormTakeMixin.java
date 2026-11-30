package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.kitchen.SurfaceWork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The pressed cheese the form hands over by hand is stamped and pays its presser (#708, {@link CheeseFormWorkMixin}). */
@Pseudo
@Mixin(targets = "net.satisfy.meadow.core.block.entity.CheeseFormBlockEntity")
abstract class CheeseFormTakeMixin extends BlockEntity {
    private CheeseFormTakeMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Shadow
    private ItemStack result;

    @Unique
    private ItemStack exile$pressing = ItemStack.EMPTY;

    @Inject(method = "takeResult", at = @At("HEAD"), require = 0)
    private void exile$taking(CallbackInfoReturnable<NonNullList<ItemStack>> cir) { exile$pressing = result.copy(); }

    /** Only the wheel counts as the dish; the leftovers handed back with it (the milk's containers) don't. */
    @Inject(method = "takeResult", at = @At("RETURN"), require = 0)
    private void exile$pressed(CallbackInfoReturnable<NonNullList<ItemStack>> cir) {
        if (level == null || exile$pressing.isEmpty()) return;
        for (ItemStack r : cir.getReturnValue()) {
            if (r.is(exile$pressing.getItem())) SurfaceWork.made(r, level, SurfaceWork.PRESS_XP, true);
        }
        exile$pressing = ItemStack.EMPTY;
    }
}

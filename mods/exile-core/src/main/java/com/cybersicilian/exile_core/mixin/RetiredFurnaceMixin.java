package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.smelting.RetiredFurnaces;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A retired furnace (the vanilla furnace and blast furnace; the smoker stays the kitchen's oven) never cooks, even fed by a funnel. */
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class RetiredFurnaceMixin {
    @Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
    private static void exile$retired(Level level, BlockPos pos, BlockState state, AbstractFurnaceBlockEntity be, CallbackInfo ci) {
        if (RetiredFurnaces.retired(state)) ci.cancel();
    }
}

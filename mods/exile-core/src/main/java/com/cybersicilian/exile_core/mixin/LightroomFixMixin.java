package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.chemistry.PhotoFixing;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A print from an unfixed roll is unfixed too (#987, {@link PhotoFixing}): Exposure's lightroom builds each print in
 * {@code createPrintResult(Frame, PrintingProcess)}; the roll sits in its slot 0. Pseudo and {@code require = 0}:
 * skipped without Exposure.
 */
@Pseudo
@Mixin(targets = "io.github.mortuusars.exposure.world.block.entity.LightroomBlockEntity")
abstract class LightroomFixMixin {
    @Inject(method = "createPrintResult", at = @At("RETURN"), require = 0)
    private void exile$unfixedPrint(@Coerce Object frame, @Coerce Object process, CallbackInfoReturnable<ItemStack> cir) {
        if ((Object) this instanceof Container room) PhotoFixing.carry(room.getItem(0), cir.getReturnValue());
    }
}

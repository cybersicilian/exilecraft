package com.cybersicilian.exile_core.mixin.compat.computercraft;

import com.cybersicilian.exile_core.compat.computercraft.TurtleLinks;
import dan200.computercraft.shared.turtle.blocks.TurtleBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep an enrolled machine locatable when it moves under its own program or crosses a dimension. */
@Mixin(value = TurtleBlockEntity.class, remap = false)
abstract class TurtleMoveMixin {
    @Inject(method = "transferStateFrom", at = @At("RETURN"), require = 1)
    private void exile$follow(TurtleBlockEntity previous, CallbackInfo ci) {
        TurtleLinks.moved(previous, (TurtleBlockEntity) (Object) this);
    }
}

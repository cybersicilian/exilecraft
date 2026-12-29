package com.cybersicilian.exile_core.mixin.compat.ars;

import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Create Ars Nouveau 1.20.6 (#3754) resets a full burner's 40-tick grace period on a positive offer,
 * even if the tank accepts nothing. Repeated rejected transfers can keep a hearth hot forever.
 * Pass through real fills, including partial fills. The original handler still owns the timer,
 * simulation, transfer limits, storage and boiler updates.
 */
@Mixin(targets = "com.KanasakiTechnologics.createarscompact.entity.SorcererBlazeBurnerBlockEntity$1", remap = false)
abstract class BurnerInputMixin {
    @ModifyVariable(method = "receiveSource(IZ)I", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int exile$roomForSource(int offered) {
        ISourceCap tank = (ISourceCap) (Object) this;
        return tank.canReceive() && tank.getSource() < tank.getSourceCapacity() ? offered : 0;
    }
}

package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.drill.CarbideHeads;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour;
import com.simibubi.create.content.kinetics.drill.DrillMovementBehaviour;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The carbide drill head (#3295) on a drill carried by a contraption: the head rides in the drill's block entity data
 * ({@link CarbideHeads#KEY}), and a carried drill without one passes over the blocks of
 * {@code #exile_core:drill/carbide} as it does over a block it cannot break. The saw shares this behaviour class and
 * is left alone. Applied only with Create loaded.
 */
@Mixin(value = BlockBreakingMovementBehaviour.class, remap = false)
abstract class DrillContraptionCarbideMixin {
    @Inject(method = "visitNewPosition", at = @At("HEAD"), cancellable = true)
    private void exile$carbideBite(MovementContext context, BlockPos pos, CallbackInfo ci) {
        if (!((Object) this instanceof DrillMovementBehaviour) || context.world == null) return;
        boolean fitted = context.blockEntityData != null && context.blockEntityData.getBoolean(CarbideHeads.KEY);
        if (!CarbideHeads.bites(fitted, context.world.getBlockState(pos))) ci.cancel();
    }
}

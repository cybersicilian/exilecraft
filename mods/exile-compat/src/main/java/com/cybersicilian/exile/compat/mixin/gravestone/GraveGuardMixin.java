package com.cybersicilian.exile.compat.mixin.gravestone;

import com.cybersicilian.exile_core.skills.Undertaking;
import de.maxhenkel.gravestone.GraveUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=GraveUtils.class,remap=false)
abstract class GraveGuardMixin {
    /** Both mining and crouched retrieval pass this gate. Never override a provider refusal. */
    @Inject(method="canBreakGrave",at=@At("RETURN"),cancellable=true,remap=false)
    private static void exile_compat$reserved(Level level,Player p,BlockPos pos,CallbackInfoReturnable<Boolean> cir) {
        if (!level.isClientSide && cir.getReturnValue() && Undertaking.reserved(level.getBlockEntity(pos),p))
            cir.setReturnValue(false);
    }
}

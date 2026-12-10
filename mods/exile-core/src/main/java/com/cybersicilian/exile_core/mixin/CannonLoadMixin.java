package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.event.SkillActs;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A munition pushed into a standing cannon with Create Big Cannons' ram rod trains Siegecraft
 * ({@link SkillActs#loadedCannon}, #915). The rod's {@code useOn} answers SUCCESS on the server only when it pushed.
 * Only vanilla types are named; Pseudo and {@code require = 0}, so it is skipped without the mod and a renamed method
 * only loses the XP. Loading an assembled cannon is {@link CannonHandLoadMixin}.
 */
@Pseudo
@Mixin(targets = "rbasamoyai.createbigcannons.equipment.manual_loading.RamRodItem")
abstract class CannonLoadMixin {
    @Inject(method = "useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;",
            at = @At("RETURN"), require = 0)
    private void exile$rammed(UseOnContext ctx, CallbackInfoReturnable<InteractionResult> cir) {
        if (ctx.getPlayer() != null && !ctx.getLevel().isClientSide() && cir.getReturnValue().consumesAction()) {
            SkillActs.loadedCannon(ctx.getPlayer(), ctx.getItemInHand());
        }
    }
}

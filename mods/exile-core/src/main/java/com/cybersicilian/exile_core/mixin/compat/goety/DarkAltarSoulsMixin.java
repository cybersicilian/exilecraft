package com.cybersicilian.exile_core.mixin.compat.goety;

import com.Polarice3.Goety.common.blocks.entities.CursedCageBlockEntity;
import com.Polarice3.Goety.common.blocks.entities.DarkAltarBlockEntity;
import com.cybersicilian.exile_core.compat.goety.GoetySouls;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The dark altar's rituals pay their soul cost from the casting player's Resonance (#645), not from a Totem of Souls
 * in a Cursed Cage under the altar: the cage check always passes, and the ritual's reads and spends of the cage's
 * souls go to {@link GoetySouls} for {@code castingPlayer} (no cage is dereferenced).
 */
@Mixin(value = DarkAltarBlockEntity.class, remap = false)
public abstract class DarkAltarSoulsMixin {
    @Inject(method = "checkCage", at = @At("HEAD"), cancellable = true)
    private void exile$noCage(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(true);
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/Polarice3/Goety/common/blocks/entities/CursedCageBlockEntity;getSouls()I"))
    private int exile$poolSouls(CursedCageBlockEntity cage) {
        return GoetySouls.souls(((DarkAltarBlockEntity) (Object) this).castingPlayer);
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/Polarice3/Goety/common/blocks/entities/CursedCageBlockEntity;decreaseSouls(I)V"))
    private void exile$spendPool(CursedCageBlockEntity cage, int souls) {
        GoetySouls.spend(((DarkAltarBlockEntity) (Object) this).castingPlayer, souls);
    }
}

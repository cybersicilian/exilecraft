package com.cybersicilian.exile_core.mixin.guns;

import com.cybersicilian.exile_core.compat.guns.IronsArmsAmmo;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Iron's Arms reloads from the bullet slots first, and a cell-fed gun from charge cells only ({@link IronsArmsAmmo}).
 * A reload loads the bullets' powder grade into the gun ({@link IronsArmsAmmo#loadGrade}, #986). Pseudo: skipped without Iron's Arms, and
 * {@code require = 0} so a renamed method in a later version only loses the slots.
 */
@Pseudo
@Mixin(targets = "io.redspace.irons_artifice.item.GunplayManager")
abstract class IronsArmsBulletSlotMixin {
    @Inject(method = "countBullets", at = @At("RETURN"), cancellable = true, require = 0)
    private static void exile$countSlots(Player player, CallbackInfoReturnable<Integer> ci) {
        ci.setReturnValue(IronsArmsAmmo.rounds(player, ci.getReturnValueI()));
    }

    @ModifyVariable(method = "consumeBullets", at = @At("HEAD"), argsOnly = true, require = 0)
    private static int exile$spendSlotsFirst(int amount, @Local(argsOnly = true) Player player) {
        IronsArmsAmmo.loadGrade(player);
        return amount - IronsArmsAmmo.take(player, amount);
    }
}
